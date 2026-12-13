/*
 *
 *  * Copyright (c) 2023-2025 Fernando Damian Petrola
 *  *
 *  * Licensed under the Apache License, Version 2.0 (the "License");
 *  * you may not use this file except in compliance with the License.
 *  * You may obtain a copy of the License at
 *  *
 *  *      http://www.apache.org/licenses/LICENSE-2.0
 *  *
 *  * Unless required by applicable law or agreed to in writing, software
 *  * distributed under the License is distributed on an "AS IS" BASIS,
 *  * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  * See the License for the specific language governing permissions and
 *  * limitations under the License.
 *
 */

package com.fpetrola.z80.bytecode.generators;

import com.fpetrola.z80.helpers.Helper;
import com.fpetrola.z80.transformations.StackAnalyzer;
import com.fpetrola.z80.blocks.Block;
import com.fpetrola.z80.bytecode.generators.helpers.BytecodeGenerationContext;
import com.fpetrola.z80.cpu.State;
import com.fpetrola.z80.minizx.emulation.GameData;
import com.fpetrola.z80.minizx.emulation.LocalMemory;
import com.fpetrola.z80.routines.Routine;
import com.fpetrola.z80.routines.RoutineManager;
import com.fpetrola.z80.se.SymbolicExecutionAdapter;
import org.apache.commons.collections4.CollectionUtils;
import org.cojen.maker.ClassMaker;
import org.cojen.maker.ClassMaker2;
import org.cojen.maker.Label;
import org.cojen.maker.MethodMaker;
import org.cojen.maker.Variable;

import java.util.*;
import org.apache.commons.collections4.MultiValuedMap;
import java.util.stream.Collectors;

import static com.fpetrola.z80.bytecode.generators.MemoryType.*;

public class StateBytecodeGenerator {
  private final String className;
  private final RoutineManager routineManager;
  private final State state;
  private final boolean translation;
  private final Class<?> translationSuperClass;
  private final Class<?> executionSuperClass;
  private final SymbolicExecutionAdapter symbolicExecutionAdapter;
  private final String base64Memory;
  private final GameData gameData;
  private Map<String, byte[]> bytecodes = new HashMap<>();

  public StateBytecodeGenerator(String className, RoutineManager routineManager, State state, boolean translation, Class<?> translationSuperClass, Class<?> executionSuperClass, SymbolicExecutionAdapter symbolicExecutionAdapter, String base64Memory, GameData gameData) {
    this.className = className;
    this.routineManager = routineManager;
    this.state = state;
    this.translation = translation;
    this.translationSuperClass = translationSuperClass;
    this.executionSuperClass = executionSuperClass;
    this.symbolicExecutionAdapter = symbolicExecutionAdapter;
    this.base64Memory = base64Memory;
    this.gameData = gameData;
  }

  private ClassMaker translate() {
    ClassLoader classLoader = StateBytecodeGenerator.class.getClassLoader();
    if (!translation)
      classLoader = ClassLoader.getSystemClassLoader();

    ClassMaker classMaker = ClassMaker2.beginExternal(className, classLoader).public_();
    if (translation) {
      classMaker.extend(translationSuperClass);
    } else {
      classMaker.extend(executionSuperClass);
    }

    MethodMaker methodMaker = classMaker.addConstructor().public_();
    methodMaker.invokeSuperConstructor();

    //createMainMethod(classMaker);

    if (translation) {
      MethodMaker getProgramBytesMaker = classMaker.addMethod(String.class, "getProgramBytes").public_();
      Variable bytes = getProgramBytesMaker.var(String.class).set(base64Memory.substring(0, Math.min(60000, base64Memory.length())));
      for (int from = 60000; from < base64Memory.length(); from += 60000)
        bytes = bytes.invoke("concat", base64Memory.substring(from, Math.min(from + 60000, base64Memory.length())));
      getProgramBytesMaker.return_(bytes);
    }
    if (symbolicExecutionAdapter.getStackAnalyzer().layoutCallSites.contains(StackAnalyzer.INTERRUPT))
      classMaker.addMethod(boolean.class, "pushesInterruptReturns").public_().return_(true);
    List<RoutineManager.CodeVariant> bankCopies = routineManager.codeVariants.stream().filter(copy -> copy.bank() != -1).toList();
    if (!bankCopies.isEmpty()) {
      MethodMaker pagedCopy = classMaker.addMethod(int.class, "pagedCopy", int.class).protected_();
      Variable address = pagedCopy.param(0), bank = pagedCopy.invoke("bank");
      bankCopies.forEach(copy -> bank.ifEq(copy.bank(), () -> address.ifGe(copy.start(), () -> address.ifLt(copy.end(), () -> pagedCopy.return_(address.add(copy.relocatedAt() - copy.start()))))));
      pagedCopy.return_(address);
    }

    BytecodeGenerationContext bytecodeGenerationContext = new BytecodeGenerationContext(routineManager, classMaker, state.getPc(), symbolicExecutionAdapter, gameData, !translation);

//    Routine routine1 = routineManager.getRoutines().stream().filter(r -> r.getEntryPoint() == 34463).findFirst().get();
//    Block block = routine1.getBlocks().get(0);
//    routine1.removeBlock(block);
//    routine1.setEntryPoint(34762);
//    routineManager.addRoutine(new Routine(block, 34463, true));
////    routine1.split(34762);

    if (!routineManager.planned) {
      routineManager.planPoppedReturns(symbolicExecutionAdapter.getStackAnalyzer());
      routineManager.planEntries(symbolicExecutionAdapter.getStackAnalyzer());
      foldJumpCyclesIntoTheirHeads();
      takeOutTheRegionsOfTheirEntries();
      new ArrayList<>(routineManager.getRoutines()).forEach(this::splitIfTooLargeForOneMethod);
      routineManager.planNonLocalReturns(symbolicExecutionAdapter.getStackAnalyzer(), bytecodeGenerationContext.routinesInJumpCycles());
    }
    if (Boolean.getBoolean("translation.reportJumpCycles"))
      routineManager.jumpCycleComponents(symbolicExecutionAdapter.getStackAnalyzer()).forEach(cycle -> System.out.println("JUMP CYCLE " + cycle.members().stream().map(r -> Helper.formatAddress(r.getEntryPoint())).toList()
          + " entered by " + cycle.entries().keySet().stream().sorted().map(cause -> cause + " " + cycle.entries().get(cause).stream().sorted().map(Helper::formatAddress).toList()).collect(java.util.stream.Collectors.joining(", "))));
    List<Routine> routines = routineManager.getRoutinesInDepth();

    RoutineBytecodeGenerator routineBytecodeGenerator1 = new RoutineBytecodeGenerator(bytecodeGenerationContext, null);
    routineBytecodeGenerator1.createMethod(0);

    routines.sort(Comparator.comparingInt(Routine::getEntryPoint));

    int[] jumpMembers = bytecodeGenerationContext.routinesInJumpCycles().stream().mapToInt(Routine::getEntryPoint).sorted().toArray();
    MethodMaker runJumps = jumpMembers.length > 0 ? classMaker.addMethod(int.class, "runJumps", int.class).public_() : null;

    routines.forEach(routine -> {
      routine.optimize();
      RoutineBytecodeGenerator routineBytecodeGenerator = new RoutineBytecodeGenerator(bytecodeGenerationContext, routine);
      routineBytecodeGenerator.getMethod(routine.getEntryPoint());
    });

    routines.forEach(routine -> {
      System.out.println(routine);
      new RoutineBytecodeGenerator(bytecodeGenerationContext, routine).generate();
    });

    addRunTimeEntries(classMaker, routines, bytecodeGenerationContext);

    if (jumpMembers.length > 0) {
      Variable next = runJumps.var(int.class).set(runJumps.param(0));
      Label loop = runJumps.label().here(), exit = runJumps.label();
      Label[] members = java.util.stream.IntStream.range(0, jumpMembers.length).mapToObj(i -> runJumps.label()).toArray(Label[]::new);
      next.set(runJumps.invoke("pagedCopy", next));
      next.switch_(exit, jumpMembers, members);
      for (int i = 0; i < jumpMembers.length; i++) {
        members[i].here();
        next.set(runJumps.invoke(RoutineBytecodeGenerator.createLabelName(routineManager, jumpMembers[i])));
        runJumps.invoke("unwinding").ifTrue(exit::goto_);
        loop.goto_();
      }
      exit.here();
      runJumps.return_(next);
    }

    return classMaker;
  }

  private void reportRunTranslated(int[] translated, List<Routine> routines, BytecodeGenerationContext bytecodeGenerationContext) {
    StackAnalyzer stackAnalyzer = symbolicExecutionAdapter.getStackAnalyzer();
    Map<String, Set<Integer>> sources = new LinkedHashMap<>();
    sources.put("externalEntries", routineManager.externalEntries);
    sources.put("jumpsOutsideTheFlow", routineManager.jumpsOutsideTheFlow.keySet());
    sources.put("dynamicInvocation", new HashSet<>(stackAnalyzer.dynamicInvocation.values()));
    sources.put("landingsOf", routines.stream().flatMap(routine -> routineManager.landingsOf(routine, stackAnalyzer, bytecodeGenerationContext.ancestorJumps()).stream()).collect(Collectors.toSet()));
    sources.put("returnPointsDropped", routines.stream().flatMap(routine -> routine.getReturnPointsDropped().values().stream()).collect(Collectors.toSet()));
    sources.put("virtualPop", routines.stream().flatMap(routine -> routine.getVirtualPop().values().stream()).map(routineManager::addressAfter).collect(Collectors.toSet()));
    Arrays.stream(translated).forEach(address -> System.out.println("RT " + Helper.formatAddress(address) + " from=" + sources.entrySet().stream().filter(source -> source.getValue().contains(address)).map(Map.Entry::getKey).collect(Collectors.joining(","))));
  }

  /** Where the run time goes into the translated code: runTranslated by address, start, the interrupt handlers and the returns off the starting stack through their methods. */
  private void addRunTimeEntries(ClassMaker classMaker, List<Routine> routines, BytecodeGenerationContext bytecodeGenerationContext) {
    java.util.stream.Stream.of(routineManager.externalEntries, bytecodeGenerationContext.dispatchedEntries).flatMap(Set::stream).distinct().filter(entry -> java.util.stream.Stream.of(bytecodeGenerationContext.enteredByAddress(), routineManager.starts, routineManager.interruptHandlers, routineManager.startingStackReturns).anyMatch(entered -> entered.contains(entry))).forEach(bytecodeGenerationContext::addEntryMethod);
    MethodMaker runTranslated = classMaker.addMethod(boolean.class, "runTranslated", int.class).protected_();
    int[] translated = bytecodeGenerationContext.methods.keySet().stream().filter(address -> routineManager.findRoutineAt(address) != null && bytecodeGenerationContext.enteredByAddress().contains(address)).mapToInt(Integer::intValue).sorted().toArray();
    if (Boolean.getBoolean("translation.reportRoutines"))
      reportRunTranslated(translated, routines, bytecodeGenerationContext);
    Label[] entries = java.util.stream.IntStream.range(0, translated.length).mapToObj(i -> runTranslated.label()).toArray(Label[]::new);
    Label none = runTranslated.label();
    runTranslated.invoke("pagedCopy", runTranslated.param(0)).switch_(none, translated, entries);
    for (int i = 0; i < translated.length; i++) {
      entries[i].here();
      enter(runTranslated, translated[i], bytecodeGenerationContext);
      runTranslated.return_(true);
    }
    none.here();
    runTranslated.return_(false);
    addEntries(classMaker, "start", routineManager.starts, "goOnFrom", bytecodeGenerationContext);
    addEntries(classMaker, "interruptTo", routineManager.interruptHandlers, "jump", bytecodeGenerationContext);
    addEntries(classMaker, "returnTo", routineManager.startingStackReturns, "goOnFrom", bytecodeGenerationContext);
  }

  /** A method of the run time that enters the translated code at these addresses through their methods, and anywhere else as {@code fallback} does. */
  private void addEntries(ClassMaker classMaker, String name, Set<Integer> addresses, String fallback, BytecodeGenerationContext context) {
    List<Integer> translated = addresses.stream().filter(address -> routineManager.findRoutineAt(address) != null).toList();
    if (translated.isEmpty())
      return;
    MethodMaker entries = classMaker.addMethod(null, name, int.class).protected_();
    Variable copy = entries.invoke("pagedCopy", entries.param(0));
    translated.forEach(address -> copy.ifEq(address, () -> enter(entries, address, context).return_()));
    entries.invoke(fallback, entries.param(0));
  }

  /** Entering translated code at an address as the run time does: at a routine's start through the method that runs its loop, else through the address's own method. */
  private MethodMaker enter(MethodMaker mm, int address, BytecodeGenerationContext context) {
    if (routineManager.findRoutineAt(address).getEntryPoint() == address)
      return context.enterThrough(mm, address);
    mm.invoke(RoutineBytecodeGenerator.createLabelName(routineManager, address));
    return mm;
  }

  /** Z80 bytes a method takes at most (-Dtranslation.methodBytes). */
  private static int maxRoutineBytes() {
    return Integer.getInteger("translation.methodBytes", 1500);
  }

  /** Routines that jump to each other around a head (a member every cycle passes through) are a loop in the head's method, the others code of the head: the frame that catches an unwinding is found by the stack, so a member where one lands is code of the head too. The head is the member that is called, or else the one entered from outside the most; a cycle with a called member besides the head, or with a jump back to an ancestor frame between members, stays as it is: those are calls and returns, not turns of a loop. */
  private void foldJumpCyclesIntoTheirHeads() {
    StackAnalyzer stackAnalyzer = symbolicExecutionAdapter.getStackAnalyzer();
    RoutineManager.AncestorJumps ancestorJumps = routineManager.ancestorJumps(stackAnalyzer);
    MultiValuedMap<Integer, Integer> callSites = routineManager.callSitesByTarget(stackAnalyzer.codeVersions);
    routineManager.jumpCycleComponents(stackAnalyzer).forEach(cycle -> {
      if (cycle.members().stream().anyMatch(from -> cycle.members().stream().anyMatch(to -> ancestorJumps.goesBack(from, to)))) {
        if (Boolean.getBoolean("translation.reportRoutines"))
          System.out.println("LOOP kept as runJumps " + cycle.members().stream().map(m -> Helper.formatAddress(m.getEntryPoint())).toList() + " jumps back to an ancestor");
        return;
      }
      Set<Routine> left = cycle.members().stream().flatMap(member -> routineManager.returnPointsOfCallsIn(member).keySet().stream()).map(site -> routineManager.getInstructionAt(site) instanceof com.fpetrola.z80.instructions.impl.Call call ? routineManager.findRoutineAt(call.getJumpAddress()) : null).collect(java.util.stream.Collectors.toSet());
      Routine head = cycle.members().stream().filter(member -> !left.contains(member) || cycle.members().stream().allMatch(left::contains)).max(Comparator.comparingInt((Routine member) -> callSites.get(member.getEntryPoint()).size()).thenComparingLong(member -> cycle.entries().values().stream().filter(member::contains).count()).thenComparing(Comparator.comparingInt(Routine::getEntryPoint).reversed())).get();
      cycle.members().stream().filter(task -> task != head).forEach(task -> routineManager.merge(task, head));
      if (Boolean.getBoolean("translation.reportRoutines"))
        System.out.println("LOOP " + Helper.formatAddress(head.getEntryPoint()) + " members " + cycle.members().stream().map(m -> Helper.formatAddress(m.getEntryPoint())).toList());
    });
  }

  private boolean hasParts(Routine routine) {
    return routineManager.outlined.values().stream().anyMatch(part -> part.parent() == routine);
  }

  /** A routine over {@link #maxRoutineBytes} calls its straight runs as methods; a run is not cut again. */
  private void splitIfTooLargeForOneMethod(Routine routine) {
    if (size(routine) > maxRoutineBytes())
      cut(routine, ControlFlowStructuring::straightRuns);
  }

  /** When Fernflower drops the whole class (it runs out of memory on a method): the biggest routine cut into parts. */
  public boolean splitBiggestRoutine() {
    return routineManager.getRoutines().stream().max(Comparator.comparingInt(StateBytecodeGenerator::size)).map(routine -> splitRoutineAt(routine.getEntryPoint())).orElse(false);
  }

  /** For a second generation of the class, which keeps the plan of the first: the routine cut into the regions its dominators choose, when it can be. */
  public boolean splitRoutineAt(int entryPoint) {
    routineManager.planned = true;
    Routine routine = routineManager.findRoutineAt(entryPoint);
    return routine != null && cut(routine, structuring -> structuring.outlines(size(routine) / 2));
  }

  /** Takes the parts {@code choice} finds out of the routine as methods it calls, none entered from outside it; when there are none, its blocks as before, unless it is in a family (a part must not end up jumped into from a block). */
  private boolean cut(Routine routine, java.util.function.Function<ControlFlowStructuring, List<ControlFlowStructuring.Outline>> choice) {
    StackAnalyzer stackAnalyzer = symbolicExecutionAdapter.getStackAnalyzer();
    RoutineManager.AncestorJumps ancestorJumps = routineManager.ancestorJumps(stackAnalyzer);
    Set<Integer> entries = entriesOf(routine, ancestorJumps);
    List<ControlFlowStructuring.Outline> outlines = choice.apply(structuringOf(routine, entries, ancestorJumps, routineManager.routinesThatMayUnwind(stackAnalyzer, ancestorJumps)));
    if (Boolean.getBoolean("translation.reportRoutines"))
      System.out.println("CUT " + routine + (routineManager.outlined.containsKey(routine) ? " part" : "") + " entries " + entries.stream().map(Helper::formatAddress).toList() + " parts " + outlines.stream().map(part -> "%s->%s %d bytes%s".formatted(Helper.formatAddress(part.entry()), part.exits().stream().map(exit -> Helper.formatAddress(exit.to())).toList(), part.nodes().size(), part.leaves() ? " leaves" : "")).toList());
    boolean inAFamily = routineManager.outlined.containsKey(routine) || hasParts(routine);
    if (outlines.isEmpty()) {
      if (Boolean.getBoolean("translation.reportRoutines"))
        System.out.println("CUT " + routine + (inAFamily ? " stays" : " by blocks"));
      return !inAFamily && split(routine);
    }
    outlines.forEach(part -> routineManager.outline(routine, part.entry(), part.nodes().stream().filter(routine::contains).collect(Collectors.toCollection(LinkedHashSet::new)), part.exits(), part.leaves()));
    return true;
  }

  private Set<Integer> entriesOf(Routine routine, RoutineManager.AncestorJumps ancestorJumps) {
    Set<Integer> entries = routineManager.entriesFromOutside(routine, routineManager.landingsOf(routine, symbolicExecutionAdapter.getStackAnalyzer(), ancestorJumps), symbolicExecutionAdapter.getStackAnalyzer().codeVersions);
    entries.addAll(routineManager.catchPointsOfCallsIn(routine).values());
    return entries;
  }

  private ControlFlowStructuring structuringOf(Routine routine, Set<Integer> entries, RoutineManager.AncestorJumps ancestorJumps, Set<Routine> unwinding) {
    return new ControlFlowStructuring(routine, routineManager, entries, symbolicExecutionAdapter.getStackAnalyzer(), ancestorJumps.landings().getOrDefault(routine, Set.of()), address -> unwinding.contains(routineManager.findRoutineAt(address)));
  }

  /** The regions the entries of a routine own outside its loops become routines of their own ({@link ControlFlowStructuring#ownedByEntries}), which the code that went there by number now jumps to, and the routine's frame calls when it catches an unwinding there ({@link RoutineManager#outline}). A part stays whole. */
  private void takeOutTheRegionsOfTheirEntries() {
    StackAnalyzer stackAnalyzer = symbolicExecutionAdapter.getStackAnalyzer();
    RoutineManager.AncestorJumps ancestorJumps = null;
    Set<Routine> unwinding = null;
    for (Routine routine : routineManager.getRoutines().stream().filter(routine -> !routineManager.outlined.containsKey(routine)).toList()) {
      if (ancestorJumps == null)
        unwinding = routineManager.routinesThatMayUnwind(stackAnalyzer, ancestorJumps = routineManager.ancestorJumps(stackAnalyzer));
      List<ControlFlowStructuring.Outline> regions = structuringOf(routine, entriesOf(routine, ancestorJumps), ancestorJumps, unwinding).ownedByEntries();
      if (Boolean.getBoolean("translation.reportRoutines") && !regions.isEmpty())
        System.out.println("ENTRIES " + routine + " split at " + regions.stream().map(region -> Helper.formatAddress(region.entry()) + "/" + region.nodes().size()).toList());
      regions.forEach(region -> routineManager.outlined.remove(routineManager.outline(routine, region.entry(), region.nodes(), region.exits(), false)));
      if (!regions.isEmpty())
        ancestorJumps = null;
    }
  }

  private boolean split(Routine routine) {
    List<Block> blocks = routine.getBlocks().stream().sorted(Comparator.comparingInt(b -> b.getRangeHandler().getStartAddress())).toList();
    blocks.subList(1, blocks.size()).forEach(block -> routine.split(block.getRangeHandler().getStartAddress(), -1));
    return blocks.size() > 1 || cutNearestToMiddleOf(blocks.get(0)).map(address -> routine.split(address, -1)).isPresent();
  }

  private Optional<Integer> cutNearestToMiddleOf(Block block) {
    int start = block.getRangeHandler().getStartAddress(), end = block.getRangeHandler().getEndAddress(), middle = (start + end) / 2;
    Comparator<Integer> nearestToMiddle = Comparator.comparingInt(target -> Math.abs(target - middle));
    return java.util.stream.Stream.concat(routineManager.callers.keySet().stream(), java.util.stream.IntStream.rangeClosed(start, end).map(address -> RoutineManager.fixedJumpTarget(routineManager.getInstructionAt(address))).boxed())
        .filter(target -> target > start && target <= end).min(nearestToMiddle)
        .or(() -> java.util.stream.IntStream.range(start + 1, end).filter(address -> routineManager.getInstructionAt(address) != null && routineManager.getInstructionAt(address) != routineManager.getInstructionAt(address - 1)).boxed().min(nearestToMiddle));
  }

  private static int size(Routine routine) {
    return routine.getBlocks().stream().mapToInt(b -> b.getRangeHandler().getEndAddress() - b.getRangeHandler().getStartAddress() + 1).sum();
  }

  public Map<String, byte[]> getBytecode() {
    ClassMaker translate = translate();
    byte[] bytes = translate.finishBytes();
    bytecodes.put(className, bytes);
    return bytecodes;
  }
}
