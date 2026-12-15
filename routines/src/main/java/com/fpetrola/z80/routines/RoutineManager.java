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

package com.fpetrola.z80.routines;

import com.fpetrola.z80.instructions.types.Instruction;
import com.fpetrola.z80.instructions.types.ConditionalInstruction;
import com.fpetrola.z80.instructions.impl.Call;
import com.fpetrola.z80.instructions.impl.Ret;
import com.fpetrola.z80.opcodes.references.ConditionAlwaysTrue;
import com.fpetrola.z80.instructions.impl.Ld;
import com.fpetrola.z80.instructions.impl.Pop;
import com.fpetrola.z80.instructions.impl.Push;
import com.fpetrola.z80.opcodes.references.Memory16BitReference;
import com.fpetrola.z80.registers.Register;
import com.fpetrola.z80.blocks.Block;
import com.fpetrola.z80.blocks.BlocksManager;
import com.fpetrola.z80.blocks.CodeBlockType;
import com.fpetrola.z80.blocks.NullBlockChangesListener;
import com.fpetrola.z80.transformations.StackAnalyzer;
import org.apache.commons.collections4.ListValuedMap;
import org.apache.commons.collections4.multimap.HashSetValuedHashMap;
import org.apache.commons.collections4.MultiValuedMap;
import org.apache.commons.collections4.multimap.ArrayListValuedHashMap;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;
import java.util.List;
import java.util.Optional;

import static java.util.Comparator.comparingInt;

public class RoutineManager {

  public ListValuedMap<Integer, Integer> callers = new ArrayListValuedHashMap<>();
  public ListValuedMap<Integer, Integer> callees = new ArrayListValuedHashMap<>();
  public final ListValuedMap<Integer, Integer> jumpsOutsideTheFlow = new ArrayListValuedHashMap<>();
  public final MultiValuedMap<Integer, Integer> returnPoints = new HashSetValuedHashMap<>();
  private final MultiValuedMap<Integer, Integer> siteReturnPoints = new HashSetValuedHashMap<>();
  public final MultiValuedMap<Integer, Integer> nonLocalReturns = new HashSetValuedHashMap<>();
  public final MultiValuedMap<Integer, Integer> nonLocalReturnPoints = new HashSetValuedHashMap<>();
  public final java.util.Set<Integer> pushedReturnSites = new java.util.HashSet<>();
  public BlocksManager blocksManager;
  private List<Routine> routines = new ArrayList<>();

  private final Map<Integer, Instruction> instructions = new HashMap<>();
  /** owners: findRoutineAt's answers since routines last changed; jumpSites, the sites with a fixed jump target (read live: generating recomputes it), and fallenFrom, by next address, the sites that fall through, built at indexedAt, the count of instructionEdits they reflect. */
  private Map<Integer, Optional<Routine>> owners = new HashMap<>();
  private int instructionEdits, indexedAt = -1;
  private final List<Integer> jumpSites = new ArrayList<>();
  private final MultiValuedMap<Integer, Integer> fallenFrom = new HashSetValuedHashMap<>();

  public RoutineManager() {
    this(new BlocksManager(new NullBlockChangesListener(), true));
  }

  public RoutineManager(BlocksManager blocksManager) {
    this.blocksManager = blocksManager;
  }

  public java.util.BitSet codeAddresses() {
    java.util.BitSet code = new java.util.BitSet(0x10000);
    new ArrayList<>(routines).forEach(routine -> routine.getBlocks().forEach(block -> code.set(block.getRangeHandler().getStartAddress(), block.getRangeHandler().getEndAddress() + 1)));
    return code;
  }

  public Routine findRoutineAt(int address) {
    return owners.computeIfAbsent(address, at -> routines.stream().filter(routine -> routine.contains(at)).findFirst()).orElse(null);
  }

  void membershipChanged() {
    owners = new HashMap<>();
  }

  public Routine findRoutineRunningFrom(int address) {
    return getInstructionAt(address) == null ? null : findRoutineAt(address);
  }

  public void forgetCode(int from, int to) {
    instructions.keySet().removeIf(address -> address >= from && address < to);
    instructionEdits++;
    new ArrayList<>(routines).forEach(routine -> {
      routine.removeBlocks(routine.getBlocks().stream().filter(block -> block.getRangeHandler().getStartAddress() >= from && block.getRangeHandler().getEndAddress() < to).toList());
      if (routine.getBlocks().isEmpty())
        removeRoutine(routine);
    });
  }

  public Routine addRoutine(Routine routine) {
    routines.add(routine);
    membershipChanged();
    routine.setRoutineManager(this);
    return routine;
  }

  public List<Routine> getRoutines() {
    return routines.stream().sorted(comparingInt(Routine::getStartAddress)).toList();
  }

  public void optimizeAll() {
    new ArrayList<>(routines).forEach(Routine::optimize);
  }

  public void createVirtualRoutines() {
    while (new ArrayList<>(routines).reversed().stream().map(Routine::splitVirtualRoutines).reduce(false, Boolean::logicalOr)) ;
    routines.removeIf(routine -> routine.getBlocks().isEmpty());
  }

  public Routine createRoutine(int startAddress, int length) {
    Block foundBlock = blocksManager.findBlockAt(startAddress);
    foundBlock.split(startAddress + length - 1);
    foundBlock = foundBlock.split(startAddress - 1, CodeBlockType.class);
    foundBlock.setType(new CodeBlockType());

    return addRoutine(new Routine(foundBlock, startAddress, false));
  }

  public void recordInstruction(int address, Instruction instruction) {
    instructions.put(address, instruction);
    instructionEdits++;
  }

  public void addReturnPoint(int callSite, int point) {
    returnPoints.put(((ConditionalInstruction<?>) instructions.get(callSite)).getJumpAddress(), point);
    siteReturnPoints.put(callSite, point);
  }

  /**
   * Every entry the recording's facts imply, decided once the exploration is over: where non-local RETs and CALL-JUMP land and what rewritten
   * code goes on to, which split routines; then the landings that depend on which routine owns what: where a RET takes data another routine
   * pushed, and where a stack reset that drops frames goes on, which no caller may be left to catch: it unwinds wherever it is reached.
   */
  public void planEntries(StackAnalyzer stackAnalyzer) {
    enteredByTheRunTime(unexplored.stream().filter(site -> !stackAnalyzer.codeVersions.inBlock(site) && isReachedByNoCode(site)).toList());
    stackAnalyzer.abandoningRets.entries().stream().filter(e -> leavesJavaFrames(e.getKey(), e.getValue(), stackAnalyzer, false)).forEach(e -> stackAnalyzer.dynamicInvocation.get(e.getKey()).forEach(target -> jumpsOutsideTheFlow.put(target, e.getKey())));
    stackAnalyzer.abandoningRets.entries().stream().filter(e -> e.getValue().how() == StackAnalyzer.Abandon.UNKNOWN_STACK).forEach(e -> enteredByTheRunTime(stackAnalyzer.dynamicInvocation.get(e.getKey())));
    externalEntries.addAll(stackAnalyzer.calledThrough.values());
    stackAnalyzer.shiftedReturns.keySet().forEach(site -> Stream.of(externalEntries, instructions.get(site) instanceof Ret ? runTimeEntries : externalEntries).forEach(entries -> entries.addAll(stackAnalyzer.dynamicInvocation.get(site))));
    stackAnalyzer.stackSwitches.keySet().forEach(ret -> runTimeEntries.addAll(stackAnalyzer.dynamicInvocation.get(ret)));
    stackAnalyzer.callContinuations.entrySet().stream().filter(e -> findRoutineAt(e.getKey()) != findRoutineAt(e.getValue())).forEach(e -> externalEntries.add(e.getValue()));
    stackAnalyzer.codeVersions.successors().entries().forEach(e -> jumpsOutsideTheFlow.put(e.getValue(), e.getKey()));
    splitAtEntriesFromOutside();
    stackAnalyzer.dataConsumedBy.entries().stream().filter(e -> findRoutineAt(e.getKey()) != findRoutineAt(e.getValue()))
        .forEach(e -> enteredByTheRunTime(stackAnalyzer.dynamicInvocation.get(e.getKey())));
    Stream.concat(routines.stream().flatMap(routine -> routine.getVirtualPop().values().stream()), stackAnalyzer.recordedResets.stream()).filter(pop -> getInstructionAt(pop) instanceof Ld).toList().forEach(reset -> {
      Stream.of(externalEntries, resumptions).forEach(entries -> entries.add(addressAfter(reset)));
      Optional.ofNullable(findRoutineAt(reset)).ifPresent(owner -> owner.getVirtualPop().putIfAbsent(reset, reset));
    });
  }

  public void planNonLocalReturns(StackAnalyzer stackAnalyzer, java.util.Set<Routine> jumpMembers) {
    stackAnalyzer.shiftedReturns.entries().forEach(e -> {
      Routine owner = findRoutineAt(e.getKey());
      Integer continuation = stackAnalyzer.callContinuations.get(e.getValue());
      if (owner != null && continuation != null && !(instructions.get(e.getKey()) instanceof Ret) && instructions.get(e.getValue()) instanceof Call call && !jumpMembers.contains(findRoutineAt(e.getValue()))
          && !(isCode(call.getJumpAddress()) ? List.of(call.getJumpAddress()) : stackAnalyzer.calledThrough.get(e.getValue())).contains(owner.getEntryPoint())) {
        nonLocalReturns.put(e.getKey(), continuation);
        nonLocalReturnPoints.put(e.getValue(), continuation);
      }
    });
    stackAnalyzer.abandoningRets.entries().stream().filter(e -> leavesJavaFrames(e.getKey(), e.getValue(), stackAnalyzer, true))
        .map(e -> Map.entry(e.getKey(), e.getValue().how() == StackAnalyzer.Abandon.POPPED_RETURN && !stackAnalyzer.codeVersions.isVersioned(e.getValue().abandonedCall()) ? -1 : e.getValue().sp())).filter(ret -> !returnPoints.containsValue(ret.getKey()) && !siteReturnPoints.containsValue(ret.getKey())).forEach(ret -> Stream.concat(stackAnalyzer.returnsConsumedBy.get(ret.getKey()).stream(), stackAnalyzer.returnSlots.get(ret.getValue()).stream())
        .filter(callSite -> instructions.get(callSite) instanceof Call).forEach(callSite -> {
          nonLocalReturns.put(ret.getKey(), addressAfter(callSite));
          nonLocalReturnPoints.put(callSite, addressAfter(callSite));
          pushedReturnSites.add(callSite);
        }));
  }

  /**
   * Whether a RET that left an inner frame behind leaves Java frames behind too: always when the inner call is still pending or the stack is
   * unknown; when a POP took the inner call's return, the virtual POP already unwound its Java frame unless the call was rewritten, or the RET
   * runs in the caller's own code, which in Java runs nested inside the callee (Rainbow Islands D44C) and is known only once routines are planned.
   */
  private boolean leavesJavaFrames(int ret, StackAnalyzer.AbandoningRet abandon, StackAnalyzer stackAnalyzer, boolean routinesPlanned) {
    if (abandon.how() != StackAnalyzer.Abandon.POPPED_RETURN || stackAnalyzer.codeVersions.isVersioned(abandon.abandonedCall()))
      return true;
    Routine caller = findRoutineAt(abandon.closedCall());
    return routinesPlanned && instructions.get(abandon.closedCall()) instanceof Call call && caller != null && findRoutineAt(ret) == caller && findRoutineAt(call.getJumpAddress()) != caller;
  }

  /** Every call whose return a virtual POP took catches the unwinding after that POP, whichever routine the exploration was in when it saw the POP (Sir Fred 8202 ends three chains); the recording makes a POP virtual when the call that ran may be another version, or when it takes for good a return another POP put back, which the exploration may have reached only with data (Sir Fred CC6B). */
  public void planPoppedReturns(StackAnalyzer stackAnalyzer) {
    stackAnalyzer.poppedCallSites.entries().stream().filter(e -> instructions.get(e.getKey()) instanceof Call && instructions.containsKey(e.getValue()) && findRoutineAt(e.getValue()) != null).forEach(e -> {
      boolean recorded = stackAnalyzer.codeVersions.isVersioned(e.getKey()) || instructions.get(e.getValue()) instanceof Pop && !stackAnalyzer.returnsPutBack.contains(e.getValue()) && stackAnalyzer.poppedCallSites.get(e.getKey()).stream().anyMatch(stackAnalyzer.returnsPutBack::contains);
      if (recorded)
        findRoutineAt(e.getValue()).getVirtualPop().put(e.getValue(), e.getValue());
      if (recorded || isVirtualPop(e.getValue()))
        addReturnPoint(e.getKey(), addressAfter(e.getValue()));
    });
  }

  public MultiValuedMap<Integer, Integer> catchPointsOfCallsIn(Routine routine) {
    MultiValuedMap<Integer, Integer> points = returnPointsOfCallsIn(routine);
    nonLocalReturnPoints.entries().stream().filter(e -> routine.contains(e.getKey())).forEach(e -> points.put(e.getKey(), e.getValue()));
    return points;
  }

  /** The returns of this routine's calls that a RET leaving other frames on the way (a non-local return) goes back to; {@code ofItsParts}: those of the calls its parts went out through instead, where no frame of the part is left to catch the return. */
  public java.util.Set<Integer> returnsOfCallsInTakenByNonLocalReturns(Routine routine, StackAnalyzer stackAnalyzer, boolean ofItsParts) {
    java.util.function.IntPredicate mine = site -> ofItsParts ? !routine.contains(site) && owns(routine, site) && outlined.get(findRoutineAt(site)).exits().stream().anyMatch(exit -> exit.from() == site) : routine.contains(site);
    return stackAnalyzer.returnsConsumedBy.entries().stream().filter(e -> mine.test(e.getValue()) && instructions.get(e.getValue()) instanceof Call && findRoutineAt(e.getKey()) != null && exitOf(e.getKey(), stackAnalyzer).kind() == Exit.NON_LOCAL)
        .map(e -> addressAfter(e.getValue())).collect(java.util.stream.Collectors.toSet());
  }

  public MultiValuedMap<Integer, Integer> returnPointsOfCallsIn(Routine routine) {
    MultiValuedMap<Integer, Integer> points = new HashSetValuedHashMap<>();
    instructions.forEach((address, instruction) -> {
      if (instruction instanceof Call call && routine.contains(address))
        points.putAll(address, returnPointsOf(address, call));
    });
    return points;
  }

  /** bank: the bank whose paging selects this variant, or -1 when its bytes select it; varying: offsets of the variable bytes that are operands read from memory, left out of the hash. */
  public record CodeVariant(int start, int end, int variableStart, int[] variableBytes, int relocatedAt, int[] code, int bank, int[] varying, int prefix, int[] instructions) {
    public int hash() {
      int[] masked = variableBytes.clone();
      for (int offset : varying)
        masked[offset] = 0;
      return java.util.Arrays.hashCode(masked);
    }

    public java.util.Set<Integer> entries(RoutineManager routineManager) {
      return routineManager.entriesInto(start, end);
    }

    public int relocated(int address) {
      return relocatedAt + prefix + address - start;
    }

    public boolean hasInstructionAt(int address) {
      return java.util.Arrays.binarySearch(instructions, address) >= 0;
    }
  }

  public final List<CodeVariant> codeVariants = new ArrayList<>();
  /** The run time enters starts, interruptHandlers, resumptions (where a stack reset goes on, whose site hands the method) and startingStackReturns (what it pops off the stack the recording started with) through their methods, not by address. */
  public final java.util.Set<Integer> externalEntries = new java.util.TreeSet<>(), runTimeEntries = new java.util.TreeSet<>(), starts = new java.util.TreeSet<>(), interruptHandlers = new java.util.TreeSet<>(), resumptions = new java.util.TreeSet<>(), startingStackReturns = new java.util.TreeSet<>();
  /** Addresses that ran in the recording and the exploration did not get to on its own. */
  public final java.util.Set<Integer> unexplored = new java.util.TreeSet<>();
  private int codeStart, codeEnd = 0x10000;
  private Map<Integer, Integer> spans = Map.of();
  private final java.util.Set<Integer> interiors = new java.util.HashSet<>();
  /** Addresses whose code only ran with another bank paged: in the starting bank they are not that code. */
  public final java.util.Set<Integer> bankedOnly = new java.util.HashSet<>();

  /** The copies of a rewritten region with an instruction at this entry into it: where the Java at the entry dispatches. */
  public List<CodeVariant> codeVariantsAt(int address) {
    return codeVariants.stream().filter(v -> v.bank() == -1 && v.hasInstructionAt(address) && v.entries(this).contains(address)).toList();
  }

  public List<CodeVariant> bankVariantsAt(int address) {
    return codeVariants.stream().filter(v -> v.bank() != -1 && address >= v.start() && address < v.end()).toList();
  }

  public java.util.Set<Integer> entriesInto(int start, int end) {
    java.util.Set<Integer> entries = new java.util.TreeSet<>(List.of(start));
    indexed(jumpSites).stream().filter(site -> (site < start || site >= end) && targetOf(site) >= start && targetOf(site) < end).forEach(site -> entries.add(targetOf(site)));
    return entries;
  }

  private int targetOf(int site) {
    return fixedJumpTarget(instructions.get(site));
  }

  private <T> T indexed(T index) {
    if (indexedAt != instructionEdits) {
      indexedAt = instructionEdits;
      jumpSites.clear();
      fallenFrom.clear();
      instructions.forEach((address, instruction) -> {
        if (fixedJumpTarget(instruction) != -1)
          jumpSites.add(address);
        if (fallsThrough(instruction))
          fallenFrom.put(addressAfter(address), address);
      });
    }
    return index;
  }

  public int originalAddress(int address) {
    return copyAt(address).map(v -> v.start() + address - v.relocatedAt() - v.prefix()).orElse(address);
  }

  /** The space the code at a relocated address is from, as a prefix for its method: the bank paged in there (b3_) or which recorded content of its region (c1_); none in the main image. */
  public String spaceOf(int address) {
    return copyAt(address).map(v -> v.bank() != -1 ? "b" + v.bank() + "_" : "c" + codeVariants.stream().filter(o -> o.bank() == -1 && o.start() == v.start()).toList().indexOf(v) + "_").orElse("");
  }

  /** The jump back to the code after the region that closes a copy: it is not an instruction of the program. */
  public boolean synthetic(int address) {
    return copyAt(address).map(v -> address < v.relocated(v.start()) || address >= v.relocated(v.end())).orElse(false);
  }

  private java.util.Optional<CodeVariant> copyAt(int address) {
    return codeVariants.stream().filter(v -> address >= v.relocatedAt() && address < v.relocatedAt() + v.code().length).findFirst();
  }

  /** {@code heads}: the members through which every cycle of the group passes, so the group is a loop around one of them. */
  public record JumpCycle(List<Routine> members, MultiValuedMap<String, Integer> entries) {}

  /** The groups of routines that jump to each other without a CALL in between (the ones {@link #routinesInJumpCycles} finds), each with where it is entered from outside: a CALL to a member, a jump into one, an external entry. */
  public List<JumpCycle> jumpCycleComponents(StackAnalyzer stackAnalyzer) {
    org.jgrapht.Graph<Routine, org.jgrapht.graph.DefaultEdge> graph = new org.jgrapht.graph.DefaultDirectedGraph<>(org.jgrapht.graph.DefaultEdge.class);
    flow(stackAnalyzer, false).forEach((from, targets) -> targets.forEach(to -> org.jgrapht.Graphs.addEdgeWithVertices(graph, from, to)));
    MultiValuedMap<Integer, Integer> callSites = callSitesByTarget(stackAnalyzer.codeVersions);
    return new org.jgrapht.alg.connectivity.KosarajuStrongConnectivityInspector<>(graph).stronglyConnectedSets().stream().filter(members -> members.size() > 1).map(members -> {
      MultiValuedMap<String, Integer> entries = new HashSetValuedHashMap<>();
      edges(stackAnalyzer, false, (from, target) -> {
        if (!members.contains(from) && members.contains(routineGoneOnAt(target)))
          entries.put("jump", target);
      });
      callSites.entries().stream().filter(e -> members.contains(findRoutineAt(e.getKey())) && !members.contains(findRoutineAt(e.getValue()))).forEach(e -> entries.put("call", e.getKey()));
      externalEntries.stream().filter(entry -> members.contains(findRoutineAt(entry))).forEach(entry -> entries.put("external", entry));
      return new JumpCycle(members.stream().sorted(comparingInt(Routine::getEntryPoint)).toList(), entries);
    }).toList();
  }

  /** Where the code goes on after the instruction at this address when it falls through: past the data a CALL with a learned continuation skips. */
  public int continuation(int address, StackAnalyzer stackAnalyzer) {
    Instruction instruction = getInstructionAt(address);
    int next = addressAfter(address);
    return instruction instanceof Call ? stackAnalyzer.callContinuations.getOrDefault(address, next) : next;
  }

  /** A part taken out of a routine as a method it calls: it goes on at one of {@code exits}, in the routine or not (when there is more than one outcome the method reports which, -1 when the routine ended), and {@code leaves} says whether it can end the routine instead, by a RET. */
  public record Outlined(Routine parent, java.util.List<Continuation> exits, boolean leaves) {
    /** Where a part goes on, {@code to}, from the instruction at {@code from}. */
    public record Continuation(int to, int from) {}

    public boolean reports() {
      return exits.size() + (leaves ? 1 : 0) > 1;
    }

    /** The exit that goes on at this address from this instruction, or from any when the instruction is not known (-1); -1 when there is none. */
    public int exit(int to, int from) {
      return java.util.stream.IntStream.range(0, exits.size()).filter(i -> exits.get(i).to() == to).boxed().min(comparingInt(i -> exits.get(i).from() == from ? 0 : 1)).orElse(-1);
    }
  }

  public final Map<Routine, Outlined> outlined = new LinkedHashMap<>();
  /** Whether a generation of the class planned the routines (entries, size, loops) and a second one must keep that plan. */
  public boolean planned;

  /** Takes these addresses out of {@code parent} as a routine of its own entered at {@code entry}, which the parent calls, also when its frame catches an unwinding there; an address a run already took (the operand of a jumped-into instruction is an address too) starts none. */
  public Routine outline(Routine parent, int entry, java.util.Set<Integer> addresses, java.util.List<Outlined.Continuation> exits, boolean leaves) {
    Routine piece = null;
    for (int first : addresses.stream().sorted().toList()) {
      if (piece != null && piece.contains(first))
        continue;
      Routine moved = parent.split(first, entry);
      int last = first;
      while (addresses.contains(addressAfter(last)))
        last = addressAfter(last);
      if (moved.contains(addressAfter(last)))
        merge(moved.split(addressAfter(last), -1), parent);
      piece = piece == null ? moved : merge(moved, piece);
    }
    piece.setEntryPoint(entry);
    outlined.put(piece, new Outlined(parent, exits, leaves));
    return piece;
  }

  public Routine merge(Routine from, Routine into) {
    into.absorb(from);
    removeRoutine(from);
    return into;
  }

  /** The parent of a part goes to it as a call, and so does a part to another of the same parent; a part goes back to its parent as a return. */
  private boolean linkedByOutlining(Routine from, Routine to) {
    Outlined part = outlined.get(to), mine = outlined.get(from);
    return part != null && (part.parent() == from || mine != null && mine.parent() == part.parent()) || mine != null && mine.parent() == to;
  }

  public java.util.Set<Routine> routinesInJumpCycles(StackAnalyzer stackAnalyzer) {
    Map<Routine, java.util.Set<Routine>> next = flow(stackAnalyzer, false);
    return next.keySet().stream().filter(routine -> reaches(next, routine, routine, new java.util.HashSet<>())).collect(java.util.stream.Collectors.toSet());
  }

  /** Jumps that go back to a routine above them in the chain of calls: the jumping routine unwinds to it instead of calling it again. */
  public record AncestorJumps(Map<Routine, java.util.Set<Routine>> targets, Map<Routine, java.util.Set<Integer>> landings) {
    public boolean goesBack(Routine from, Routine to) {
      return targets.getOrDefault(from, java.util.Set.of()).contains(to);
    }
  }

  public AncestorJumps ancestorJumps(StackAnalyzer stackAnalyzer) {
    Map<Routine, java.util.Set<Routine>> jumps = flow(stackAnalyzer, false), all = flow(stackAnalyzer, true), back = new HashMap<>();
    all.forEach((from, tos) -> tos.forEach(to -> back.computeIfAbsent(to, k -> new java.util.HashSet<>()).add(from)));
    Map<Routine, java.util.Set<Routine>> targets = new HashMap<>();
    jumps.forEach((from, tos) -> {
      java.util.Set<Routine> reachingFrom = reachable(back, from);
      tos.stream().filter(to -> reachingFrom.contains(to) && !reaches(jumps, to, from, new java.util.HashSet<>())).forEach(to -> targets.computeIfAbsent(from, k -> new java.util.HashSet<>()).add(to));
    });
    Map<Routine, java.util.Set<Integer>> landings = new HashMap<>();
    edges(stackAnalyzer, false, (from, target) -> {
      Routine to = enteredAt(from, target);
      if (to != null && targets.getOrDefault(from, java.util.Set.of()).contains(to))
        landings.computeIfAbsent(to, k -> new java.util.HashSet<>()).add(target);
    });
    return new AncestorJumps(targets, landings);
  }

  /** Where each CALL or RST goes, by target, also in the recorded versions of rewritten code: a target inside another routine is entered there, through its owner's dispatch. */
  public MultiValuedMap<Integer, Integer> callSitesByTarget(CodeVersions versions) {
    MultiValuedMap<Integer, Integer> sites = new HashSetValuedHashMap<>();
    instructions.forEach((address, recorded) -> Stream.concat(Stream.of(recorded), versions.instructionVersions(address).stream().map(bytes -> versions.decode(address, bytes))).forEach(instruction -> instruction.accept(new com.fpetrola.z80.base.InstructionVisitor<>() {
      public boolean visitingCall(Call call) {
        return sites.put(call.getJumpAddress(), address);
      }
      public void visitingRst(com.fpetrola.z80.instructions.impl.RST rst) {
        sites.put(rst.getP(), address);
      }
    })));
    return sites;
  }

  /** A POP in this routine, or one that falls through into it, took the return of the call that runs it. */
  public boolean takesItsCallersReturn(Routine routine, StackAnalyzer stackAnalyzer) {
    return !callersWhoseReturnIsTaken(routine, -1, stackAnalyzer).isEmpty();
  }

  /** The routines holding the calls whose return a POP in this routine (or falling into it) takes and that this routine has not pushed back after that POP on its way to {@code site}: their frames are the ones a jump there goes back to. */
  public java.util.Set<Routine> callersWhoseReturnIsTaken(Routine routine, int site, StackAnalyzer stackAnalyzer) {
    return stackAnalyzer.poppedCallSites.entries().stream().filter(e -> routineGoneOnAt(e.getValue()) == routine && getInstructionAt(e.getKey()) != null)
        .filter(e -> stackAnalyzer.pushedValues.entries().stream().noneMatch(push -> push.getValue() == addressAfter(e.getKey()) && (!routine.contains(e.getValue()) || reachesWithin(routine, e.getValue(), push.getKey())) && reachesWithin(routine, push.getKey(), site)))
        .map(e -> findRoutineAt(e.getKey())).filter(java.util.Objects::nonNull).collect(java.util.stream.Collectors.toSet());
  }

  /** Whether code at {@code from} goes on, inside the routine, to {@code to}. */
  private boolean reachesWithin(Routine routine, int from, int to) {
    java.util.Deque<Integer> pending = new java.util.ArrayDeque<>(List.of(from));
    java.util.Set<Integer> seen = new java.util.HashSet<>();
    while (!pending.isEmpty()) {
      int at = pending.pop();
      if (at == to)
        return true;
      Instruction instruction = instructions.get(at);
      if (!routine.contains(at) || instruction == null || !seen.add(at))
        continue;
      if (fallsThrough(instruction))
        pending.push(addressAfter(at));
      if (!(instruction instanceof Call) && fixedJumpTarget(instruction) != -1)
        pending.push(fixedJumpTarget(instruction));
    }
    return false;
  }

  /** Routines whose translation can leave the frames of their callers (an unwinding): they do it themselves, go on through code resolved only at run time, or call or jump to one that can. */
  public java.util.Set<Routine> routinesThatMayUnwind(StackAnalyzer stackAnalyzer, AncestorJumps ancestorJumps) {
    java.util.Set<Routine> unwinding = new java.util.HashSet<>();
    instructions.forEach((address, instruction) -> {
      Routine owner = findRoutineAt(address);
      if (owner != null && unwindsAt(owner, address, instruction, stackAnalyzer))
        unwinding.add(owner);
    });
    routines.stream().filter(routine -> !routine.getVirtualPop().isEmpty() || ancestorJumps.targets().containsKey(routine) && takesItsCallersReturn(routine, stackAnalyzer)).forEach(unwinding::add);
    Map<Routine, java.util.Set<Routine>> back = new HashMap<>();
    flow(stackAnalyzer, true).forEach((from, tos) -> tos.forEach(to -> back.computeIfAbsent(to, k -> new java.util.HashSet<>()).add(from)));
    new ArrayList<>(unwinding).forEach(routine -> unwinding.addAll(reachable(back, routine)));
    return unwinding;
  }

  private boolean unwindsAt(Routine owner, int address, Instruction instruction, StackAnalyzer stackAnalyzer) {
    if (nonLocalReturns.containsKey(address) || !stackAnalyzer.codeVersions.instructionVersions(address).isEmpty() || !codeVariantsAt(address).isEmpty()
        || java.util.stream.IntStream.range(0, instruction.getLength()).anyMatch(i -> stackAnalyzer.codeVersions.mutant().contains(Space.next(address, i))))
      return true;
    if (instruction instanceof Ret)
      return java.util.Set.of(Exit.NON_LOCAL, Exit.DISPATCH).contains(exitOf(address, stackAnalyzer).kind());
    return instruction instanceof ConditionalInstruction<?> jump && jump.getPositionOpcodeReference() instanceof com.fpetrola.z80.registers.Register;
  }

  /** The routine the code at this address goes on in: instructions of no routine (a virtual POP) fall through to the next one. */
  public Routine routineGoneOnAt(int address) {
    for (int at = address, steps = 0; steps < 16; steps++) {
      Routine owner = findRoutineAt(at);
      Instruction instruction = instructions.get(at);
      if (owner != null || instruction == null || !fallsThrough(instruction))
        return owner;
      at = addressAfter(at);
    }
    return null;
  }

  private static java.util.Set<Routine> reachable(Map<Routine, java.util.Set<Routine>> next, Routine from) {
    java.util.Set<Routine> seen = new java.util.HashSet<>();
    java.util.Deque<Routine> pending = new java.util.ArrayDeque<>(List.of(from));
    while (!pending.isEmpty())
      next.getOrDefault(pending.pop(), java.util.Set.of()).forEach(to -> {
        if (seen.add(to))
          pending.push(to);
      });
    return seen;
  }

  /** How control goes from routine to routine, with a call going on at its return points when a POP left the callee's frame. */
  private Map<Routine, java.util.Set<Routine>> flow(StackAnalyzer stackAnalyzer, boolean withCalls) {
    Map<Routine, java.util.Set<Routine>> next = new HashMap<>();
    java.util.function.BiConsumer<Routine, Integer> edge = (from, target) -> {
      Routine to = enteredAt(from, target);
      if (to != null && to != from && !(outlined.containsKey(from) && outlined.get(from).parent() == to) && (withCalls || !linkedByOutlining(from, to)))
        next.computeIfAbsent(from, k -> new java.util.HashSet<>()).add(to);
    };
    edges(stackAnalyzer, withCalls, edge);
    instructions.forEach((address, instruction) -> {
      if (instruction instanceof Call call && findRoutineAt(address) != null)
        returnPointsOf(address, call).forEach(point -> edge.accept(findRoutineAt(address), point));
    });
    return next;
  }

  /** The routine that going on at the address from {@code from} enters: the head of a part of another family, since a part is entered through its head's method. */
  private Routine enteredAt(Routine from, int target) {
    Routine to = routineGoneOnAt(target);
    return to != null && outlined.containsKey(to) && topParent(to) != topParent(from) ? topParent(to) : to;
  }

  /** Where the Java of a call goes on when the callee's frame was left by a POP that took its return. */
  private java.util.Set<Integer> returnPointsOf(int site, Call call) {
    java.util.Set<Integer> points = new java.util.HashSet<>(returnPoints.get(call.getJumpAddress()));
    points.addAll(siteReturnPoints.get(site));
    return points;
  }

  private void edges(StackAnalyzer stackAnalyzer, boolean withCalls, java.util.function.BiConsumer<Routine, Integer> edge) {
    instructions.forEach((address, instruction) -> {
      Routine from = findRoutineAt(address);
      if (from != null)
        goesOnAt(address, from, stackAnalyzer, withCalls).forEach(target -> edge.accept(!withCalls && outlined.containsKey(from) && topParent(from) != topParent(routineGoneOnAt(target)) ? topParent(from) : from, target));
    });
  }

  /** Where the instruction at an address goes on, as its Java does: the copies of a rewritten region at its entry, the continuation when it falls through, a fixed jump target (also of every recorded version of the instruction), the recorded targets of a jump through a register or of a RET used as a jump. A CALL, and a JP through a register that is a simulated call (its continuation pushed), reach their target only {@code withCalls}. */
  public java.util.Set<Integer> goesOnAt(int address, Routine routine, StackAnalyzer stackAnalyzer, boolean withCalls) {
    Instruction instruction = instructions.get(address);
    java.util.Set<Integer> targets = new java.util.LinkedHashSet<>();
    codeVariantsAt(address).forEach(copy -> targets.add(copy.relocated(address)));
    if (!targets.isEmpty())
      return targets;
    if (fallsThrough(instruction))
      targets.add(continuation(address, stackAnalyzer));
    if (instruction instanceof Ret)
      targets.addAll(stackAnalyzer.getInvocationsSet(address));
    else if (instruction instanceof ConditionalInstruction<?> jump && (withCalls || !(jump instanceof Call) && exitOfJump(address, routine, stackAnalyzer) != Exit.SIMULATED_CALL))
      targets.addAll(jump.getPositionOpcodeReference() instanceof Register ? stackAnalyzer.getInvocationsSet(address) : List.of(jump.getJumpAddress()));
    stackAnalyzer.codeVersions.instructionVersions(address).stream().map(bytes -> stackAnalyzer.codeVersions.decode(address, bytes)).filter(version -> withCalls || !(version instanceof Call))
        .mapToInt(RoutineManager::fixedJumpTarget).filter(target -> target != -1).forEach(targets::add);
    return targets;
  }

  private static boolean reaches(Map<Routine, java.util.Set<Routine>> next, Routine from, Routine target, java.util.Set<Routine> visited) {
    return next.getOrDefault(from, java.util.Set.of()).stream().anyMatch(to -> to == target || visited.add(to) && reaches(next, to, target, visited));
  }

  public void setCodeRange(int codeStart, int codeEnd) {
    this.codeStart = codeStart;
    this.codeEnd = codeEnd;
  }

  public void setSpans(Map<Integer, Integer> spans) {
    this.spans = spans;
    spans.forEach((address, length) -> {
      for (int i = 1; i < length; i++)
        interiors.add(Space.next(address, i));
    });
    interiors.removeAll(spans.keySet());
  }

  public boolean ranInTheRecording(int address) {
    return copyAt(address).filter(copy -> copy.bank() != -1).map(copy -> copy.hasInstructionAt(originalAddress(address))).orElseGet(() -> spans.containsKey(originalAddress(address)));
  }

  public boolean isCode(int address) {
    return copyAt(address).map(copy -> copy.bank() != -1 || synthetic(address) || !interiors.contains(originalAddress(address))).orElseGet(() -> address >= codeStart && address < codeEnd && !interiors.contains(address) && !bankedOnly.contains(address));
  }

  public boolean isCalledFrom(Routine routine, int callAddress) {
    return !(getInstructionAt(callAddress) instanceof Call call && isCode(call.getJumpAddress()) && !routine.contains(call.getJumpAddress()));
  }

  /** The addresses of the routine, other than its entry, that code outside it comes in at: {@link #isEnteredAt} (from outside its owner's family, one of the given landings, or any CALL or RST, since in Java a call enters the method again), or a jump from outside it and its own parts; what its method dispatches and what its parent forwards to it. */
  public java.util.Set<Integer> entriesFromOutside(Routine routine, java.util.Set<Integer> landings, CodeVersions versions) {
    MultiValuedMap<Integer, Integer> sites = callSitesByTarget(versions);
    java.util.Set<Integer> candidates = new java.util.TreeSet<>(externalEntries);
    candidates.addAll(callers.keySet());
    candidates.addAll(sites.keySet());
    candidates.addAll(landings);
    candidates.addAll(jumpsOutsideTheFlow.keySet());
    candidates.addAll(returnPoints.values());
    candidates.addAll(siteReturnPoints.values());
    indexed(jumpSites).forEach(site -> candidates.add(targetOf(site)));
    indexed(fallenFrom).entries().stream().filter(e -> !routine.contains(e.getValue())).forEach(e -> candidates.add(e.getKey()));
    candidates.removeIf(address -> !routine.contains(address) || address == routine.getEntryPoint() || getInstructionAt(address) == null || !isEnteredAt(routine, address, landings, sites) && callers.get(address).stream().allMatch(caller -> owns(routine, caller)));
    return candidates;
  }

  public boolean isEnteredAt(Routine owner, int address, java.util.Set<Integer> landings, MultiValuedMap<Integer, Integer> sites) {
    return isEnteredFromOutside(owner, address) || landings.contains(address) || !sites.get(address).isEmpty();
  }

  /** Where code that left the routine's frame comes back into it: the targets of ancestor jumps to it, the returns of its calls that a non-local return goes back to, and those of its calls that were pending when every frame was thrown away. */
  public java.util.Set<Integer> landingsOf(Routine routine, StackAnalyzer stackAnalyzer, AncestorJumps ancestorJumps) {
    java.util.Set<Integer> landings = new java.util.HashSet<>(ancestorJumps.landings().getOrDefault(routine, java.util.Set.of()));
    landings.addAll(returnsOfCallsInTakenByNonLocalReturns(routine, stackAnalyzer, false));
    stackAnalyzer.callsLeftWithoutFrame.stream().filter(routine::contains).forEach(site -> landings.add(addressAfter(site)));
    return landings;
  }

  /** The run time goes to these addresses by address (runTranslated); code outside their routines enters there too. */
  public void enteredByTheRunTime(java.util.Collection<Integer> entries) {
    runTimeEntries.addAll(entries);
    externalEntries.addAll(entries);
  }

  /** Whether the address is in the routine or in a part of it: what a part does, its parent does. */
  public boolean owns(Routine owner, int address) {
    for (Routine routine = findRoutineAt(address); routine != null; routine = outlined.containsKey(routine) ? outlined.get(routine).parent() : null)
      if (routine == owner)
        return true;
    return false;
  }

  public Routine topParent(Routine routine) {
    while (outlined.containsKey(routine))
      routine = outlined.get(routine).parent();
    return routine;
  }

  public boolean isEnteredFromOutside(Routine owner, int address) {
    return owner.getEntryPoint() != address && (jumpsOutsideTheFlow.get(address).stream().anyMatch(caller -> !owns(owner, caller)) || indexed(fallenFrom).get(address).stream().anyMatch(from -> !owns(owner, from) && findRoutineAt(from) != null)
        || externalEntries.contains(address) || isJumpedIntoFromOtherRoutine(owner, address) || isReturnPointOfCallFromOutside(owner, address));
  }

  private boolean isReturnPointOfCallFromOutside(Routine owner, int address) {
    return returnPoints.entries().stream().anyMatch(point -> point.getValue() == address
        && indexed(jumpSites).stream().anyMatch(site -> instructions.get(site) instanceof Call call && call.getJumpAddress() == point.getKey() && !owns(owner, site)))
        || siteReturnPoints.entries().stream().anyMatch(point -> point.getValue() == address && !owns(owner, point.getKey()));
  }

  /** The stack-trick cuts: a tail after a POP that took a return (what runs there belongs to the routine the POP went back to) or at the return of a call from outside, that only runs to the end of its block, whatever follows the block; ControlFlowStructuring.ownedByEntries only takes regions that never come back into the routine. */
  private void splitAtEntriesFromOutside() {
    java.util.Set<Integer> candidates = new java.util.TreeSet<>(externalEntries);
    candidates.addAll(callers.keySet());
    candidates.addAll(jumpsOutsideTheFlow.keySet());
    indexed(jumpSites).forEach(site -> candidates.add(targetOf(site)));
    candidates.addAll(indexed(fallenFrom).keySet());
    routines.forEach(routine -> routine.getBlocks().forEach(block -> candidates.add(block.getRangeHandler().getStartAddress())));
    for (boolean changed = true; changed; ) {
      changed = false;
      for (int address : candidates) {
        Routine owner = findRoutineAt(address);
        if (owner != null && owner.getEntryPoint() != address && isEnteredFromOutside(owner, address) && (isReturnPointOfCallFromOutside(owner, address) || isVirtualPop(addressBefore(address))) && reachesOnlyItsOwnTail(owner, address))
          changed |= owner.splitAt(address);
      }
    }
  }

  private boolean isVirtualPop(int pop) {
    return routines.stream().anyMatch(routine -> routine.getVirtualPop().containsValue(pop));
  }

  private boolean reachesOnlyItsOwnTail(Routine owner, int entry) {
    int end = owner.findBlockOf(entry).getRangeHandler().getEndAddress();
    boolean enteredMidTail = indexed(jumpSites).stream().anyMatch(site -> owner.contains(site) && (site < entry || site > end) && targetOf(site) > entry && targetOf(site) <= end);
    java.util.Deque<Integer> pending = new java.util.ArrayDeque<>(List.of(entry));
    java.util.Set<Integer> seen = new java.util.HashSet<>();
    while (!enteredMidTail && !pending.isEmpty()) {
      int address = pending.pop();
      if (!seen.add(address) || !owner.contains(address))
        continue;
      if (address < entry || address > end)
        return false;
      Instruction instruction = instructions.get(address);
      if (instruction != null && fixedJumpTarget(instruction) != -1)
        pending.push(fixedJumpTarget(instruction));
      if (instruction != null && fallsThrough(instruction))
        pending.push(addressAfter(address));
    }
    return !enteredMidTail;
  }

  public boolean isJumpedIntoFromOtherRoutine(Routine routine) {
    return isJumpedIntoFromOtherRoutine(routine, routine.getEntryPoint());
  }

  public boolean isJumpedIntoFromOtherRoutine(Routine routine, int entry) {
    Stream<Integer> staticJumps = indexed(jumpSites).stream().filter(site -> jumpsTo(instructions.get(site), entry));
    return Stream.concat(staticJumps, callers.get(entry).stream()).anyMatch(pc -> !owns(routine, pc) && findRoutineAt(pc) != null);
  }

  private static boolean jumpsTo(Instruction instruction, int target) {
    return !(instruction instanceof Call) && fixedJumpTarget(instruction) == target;
  }

  public static int fixedJumpTarget(Instruction instruction) {
    return instruction instanceof ConditionalInstruction<?> jump && !(jump instanceof Ret) && !(jump.getPositionOpcodeReference() instanceof com.fpetrola.z80.registers.Register) ? jump.getJumpAddress() : -1;
  }

  public static boolean fallsThrough(Instruction instruction) {
    if (instruction instanceof Call)
      return true;
    return !(instruction instanceof ConditionalInstruction<?> conditional && conditional.getCondition() instanceof ConditionAlwaysTrue);
  }

  public Instruction getInstructionAt(int address) {
    return instructions.get(address);
  }

  public int addressBefore(int address) {
    for (int length = 1; length <= 4; length++)
      if (getInstructionAt(address - length) != null && getInstructionAt(address - length).getLength() == length)
        return address - length;
    return -1;
  }

  public Stream<Integer> fixedStoreTargets(CodeVersions versions, int[] memory) {
    return instructions.entrySet().stream().flatMap(e -> versions.fixedStoreTargets(e.getKey(), e.getValue(), memory).stream().map(target -> inBankOf(e.getKey(), target)));
  }

  /** A store from code relocated out of a bank hits that bank's copy, not the code the starting bank has at the same address. */
  private int inBankOf(int site, int target) {
    return codeVariants.stream().filter(v -> v.bank() != -1 && site >= v.relocatedAt() && site < v.relocated(v.end()) && target >= v.start() && target < v.end()).findFirst().map(v -> v.relocated(target)).orElse(target);
  }

  public int spanOf(int address, Instruction instruction) {
    return instruction instanceof Call ? spans.getOrDefault(address, instruction.getLength()) : instruction.getLength();
  }

  public int addressAfter(int address) {
    return Space.next(address, instructions.get(address).getLength());
  }

  public void reset() {
    blocksManager.clear();
    Stream.of(instructions, outlined).forEach(Map::clear);
    Stream.of(callees, callers, jumpsOutsideTheFlow, returnPoints, siteReturnPoints, nonLocalReturns, nonLocalReturnPoints).forEach(MultiValuedMap::clear);
    Stream.of(routines, codeVariants, pushedReturnSites, externalEntries, runTimeEntries, starts, interruptHandlers, resumptions, startingStackReturns, unexplored, interiors, bankedOnly).forEach(java.util.Collection::clear);
    spans = Map.of();
    planned = false;
    membershipChanged();
    instructionEdits++;
  }

  public void removeRoutine(Routine routine) {
    routines.remove(routine);
    membershipChanged();
  }

  /** The routine a PUSH plants as the continuation its data RET takes (LD r,(nn); PUSH r of one recorded value, never popped nor read by address), or null. */
  public Integer plantedContinuation(int push, StackAnalyzer stackAnalyzer) {
    java.util.Collection<Integer> values = stackAnalyzer.pushedValues.get(push);
    if (!stackAnalyzer.dataConsumedBy.containsValue(push) || stackAnalyzer.pushesTakenByPops.contains(push) || stackAnalyzer.observesStackLayout() || values.size() != 1
        || !(getInstructionAt(push) instanceof Push pushInstruction && pushInstruction.getTarget() instanceof Register pushed
        && getInstructionAt(addressBefore(push)) instanceof Ld ld && ld.getSource() instanceof Memory16BitReference && ld.getTarget() instanceof Register loaded && loaded.getName().equals(pushed.getName())))
      return null;
    int value = values.iterator().next();
    Routine target = findRoutineAt(value);
    return target != null && target.getEntryPoint() == value ? value : null;
  }

  /** What a RET does in Java, decided from the stack facts once the routines are planned. */
  public enum Exit {SWITCH_STACK, NON_LOCAL, CONTINUATION, DISPATCH, DROP, RETURN, SIMULATED_CALL}

  public record RetExit(Exit kind, int continuation) {
  }

  /** A CALL pushes its return address for real when a POP takes it outside the routine's own return points or puts it back, or when a plan needs it on the stack (layout, non-local returns). */
  public boolean pushesReturnAddress(int callSite, Routine routine, StackAnalyzer stackAnalyzer) {
    return stackAnalyzer.poppedCallSites.containsKey(callSite) && (!routine.getReturnPoints().containsKey(callSite) || stackAnalyzer.poppedCallSites.get(callSite).stream().anyMatch(stackAnalyzer.returnsPutBack::contains)) || pushedReturnSites.contains(callSite)
        || stackAnalyzer.returnsConsumedBy.entries().stream().anyMatch(e -> e.getValue() == callSite && takesAReturnPushedBack(e.getKey(), stackAnalyzer));
  }

  /** A JP through a register after pushing where to go on is a call, and so is a jump back into a routine after stepping SP back over the return it took (Movie FEAE DEC SP; DEC SP; JP NC,FAFC); otherwise it goes on at its recorded targets, and a shifted return has nowhere else to go. */
  public Exit exitOfJump(int site, Routine routine, StackAnalyzer stackAnalyzer) {
    List<Integer> left = ownDataLeftForOthers(site, routine, stackAnalyzer);
    if (stackAnalyzer.getSimulatedCallsPcs().contains(site) && left.stream().noneMatch(push -> plantedContinuation(push, stackAnalyzer) != null) || left.stream().anyMatch(push -> getInstructionAt(push) instanceof com.fpetrola.z80.instructions.impl.Dec16))
      return Exit.SIMULATED_CALL;
    return stackAnalyzer.shiftedReturns.containsKey(site) ? Exit.DROP : Exit.DISPATCH;
  }

  /** The data a site's routine pushed that a RET of another routine takes, still on the stack when the site leaves. */
  public List<Integer> ownDataLeftForOthers(int site, Routine routine, StackAnalyzer stackAnalyzer) {
    Instruction leaving = getInstructionAt(site);
    Stream<Integer> below = stackAnalyzer.dataOnTopAt.get(site).stream();
    Stream<Integer> onTop = leaving instanceof Ret ? stackAnalyzer.getInvocationsSet(site).stream().flatMap(target -> stackAnalyzer.dataOnTopAt.get(target).stream()) : leaving instanceof Push ? Stream.concat(Stream.of(site), below) : below;
    return onTop.distinct().filter(push -> owns(routine, push) && stackAnalyzer.dataConsumedBy.entries().stream().anyMatch(e -> e.getValue().equals(push) && !owns(routine, e.getKey()))).toList();
  }

  /** The values a RET that also returns to callers may find on top as data its family pushed for it (pushes real in Java, values the RET was seen going to): it goes on at the one it finds, and returns otherwise. Data another routine pushed is that routine's to go on with when the RET returns to it. */
  public java.util.Set<Integer> dataValuesTakenBy(int ret, StackAnalyzer stackAnalyzer) {
    if (stackAnalyzer.shiftedReturns.containsKey(ret))
      return java.util.Set.of();
    Routine family = topParent(findRoutineAt(ret));
    java.util.Set<Integer> targets = stackAnalyzer.getInvocationsSet(ret);
    return stackAnalyzer.dataConsumedBy.get(ret).stream().filter(push -> owns(family, push) && pushedForReal(push, stackAnalyzer)).flatMap(push -> stackAnalyzer.pushedValues.get(push).stream()).filter(targets::contains).collect(java.util.stream.Collectors.toCollection(java.util.TreeSet::new));
  }

  /** A push stays real in Java unless it plants a continuation that only a RET of its own method takes, and only as that continuation: one a RET of another method takes must be on the stack for that RET, or for the pusher once it returns, to find; a RET that also returns to callers must find it there to tell it from their returns. */
  public boolean pushedForReal(int push, StackAnalyzer stackAnalyzer) {
    Routine mine = findRoutineAt(push);
    return plantedContinuation(push, stackAnalyzer) == null || stackAnalyzer.dataConsumedBy.entries().stream().anyMatch(e -> e.getValue().equals(push) && (findRoutineAt(e.getKey()) != mine || stackAnalyzer.returnsConsumedBy.get(e.getKey()).stream().anyMatch(callSite -> callSite != -1)));
  }

  /** This RET sometimes takes a return that a virtual POP (one of no routine) had taken off the stack and that was pushed back: it goes where the word says, every caller it returns to having pushed its return. */
  private boolean takesAReturnPushedBack(int ret, StackAnalyzer stackAnalyzer) {
    return stackAnalyzer.returnsConsumedBy.get(ret).stream().anyMatch(callSite -> callSite != -1 && stackAnalyzer.poppedCallSites.get(callSite).stream().anyMatch(pop -> findRoutineAt(pop) == null) && !stackAnalyzer.callContinuations.containsKey(callSite) && getInstructionAt(callSite) != null && findRoutineAt(ret) != null && !findRoutineAt(ret).contains(callSite));
  }

  public RetExit exitOf(int ret, StackAnalyzer stackAnalyzer) {
    Routine mine = findRoutineAt(ret);
    List<Integer> ownPushes = stackAnalyzer.dataConsumedBy.get(ret).stream().filter(mine::contains).toList();
    List<Integer> familyPushes = stackAnalyzer.dataConsumedBy.get(ret).stream().filter(push -> owns(topParent(mine), push)).toList();
    Integer continuation = ownPushes.size() == 1 && !pushedForReal(ownPushes.get(0), stackAnalyzer) ? plantedContinuation(ownPushes.get(0), stackAnalyzer) : null;
    boolean returnsToACaller = stackAnalyzer.returnsConsumedBy.get(ret).stream().anyMatch(callSite -> callSite != -1);
    boolean consumesData = stackAnalyzer.dataConsumedBy.containsKey(ret) ? !familyPushes.isEmpty() && !returnsToACaller : !stackAnalyzer.dynamicInvocation.get(ret).isEmpty();
    if (stackAnalyzer.stackSwitches.containsKey(ret))
      return new RetExit(Exit.SWITCH_STACK, -1);
    if (nonLocalReturns.containsKey(ret) || takesAReturnPushedBack(ret, stackAnalyzer))
      return new RetExit(Exit.NON_LOCAL, -1);
    if (continuation != null)
      return new RetExit(Exit.CONTINUATION, continuation);
    if (consumesData && !stackAnalyzer.shiftedReturns.containsKey(ret))
      return new RetExit(Exit.DISPATCH, -1);
    return new RetExit(Exit.RETURN, -1);
  }

  /** Code at a routine's entry that no other translated code falls, jumps or calls into. */
  private boolean isReachedByNoCode(int address) {
    Routine owner = findRoutineAt(address);
    return owner != null && owner.getEntryPoint() == address && Stream.concat(indexed(fallenFrom).get(address).stream(), indexed(jumpSites).stream().filter(site -> targetOf(site) == address)).allMatch(site -> owns(owner, site) || findRoutineAt(site) == null);
  }

  /** A RET that only goes back to whoever called its routine, as a RET of no routine does: nothing on the stack is for it to take. */
  public boolean onlyReturns(int ret, StackAnalyzer stackAnalyzer) {
    return findRoutineAt(ret) == null || exitOf(ret, stackAnalyzer).kind() == Exit.RETURN && dataValuesTakenBy(ret, stackAnalyzer).isEmpty();
  }

  public List<Routine> getRoutinesInDepth() {
    return routines.stream().flatMap(routine -> routine.getAllRoutines().stream()).collect(java.util.stream.Collectors.toCollection(ArrayList::new));
  }
}
