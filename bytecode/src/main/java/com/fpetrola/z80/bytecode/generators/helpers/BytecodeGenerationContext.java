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

package com.fpetrola.z80.bytecode.generators.helpers;

import com.fpetrola.z80.minizx.emulation.GameData;
import com.fpetrola.z80.registers.Register;
import com.fpetrola.z80.routines.RoutineManager;
import com.fpetrola.z80.se.SymbolicExecutionAdapter;
import org.cojen.maker.ClassMaker;
import org.cojen.maker.MethodMaker;

import java.util.HashMap;
import java.util.Map;

public class BytecodeGenerationContext {
  public RoutineManager routineManager;
  public boolean optimize16Convertion = false;
  public ClassMaker cm;
  public Map<Integer, MethodMaker> methods;
  /** Addresses a method's start dispatches to: each gets an entry method, for whoever reaches it by address at run time. */
  public final java.util.Set<Integer> dispatchedEntries = new java.util.TreeSet<>();
  private java.util.Set<Integer> emulatedTargets, enteredByAddress;
  public Register pc;
  public SymbolicExecutionAdapter symbolicExecutionAdapter;
  public GameData gameData;
  public final boolean direct;
  private java.util.Set<com.fpetrola.z80.routines.Routine> routinesInJumpCycles;

  public java.util.Set<com.fpetrola.z80.routines.Routine> routinesInJumpCycles() {
    if (routinesInJumpCycles == null)
      routinesInJumpCycles = routineManager.routinesInJumpCycles(symbolicExecutionAdapter.getStackAnalyzer());
    return routinesInJumpCycles;
  }

  private org.apache.commons.collections4.MultiValuedMap<Integer, Integer> callSitesByTarget;

  public java.util.Collection<Integer> callSitesOf(int target) {
    if (callSitesByTarget == null)
      callSitesByTarget = routineManager.callSitesByTarget();
    return callSitesByTarget.get(target);
  }

  private java.util.Set<com.fpetrola.z80.routines.Routine> routinesThatMayUnwind;

  public boolean mayUnwind(com.fpetrola.z80.routines.Routine routine) {
    if (routinesThatMayUnwind == null)
      routinesThatMayUnwind = routineManager.routinesThatMayUnwind(symbolicExecutionAdapter.getStackAnalyzer(), ancestorJumps());
    return routinesThatMayUnwind.contains(routine);
  }

  private RoutineManager.AncestorJumps ancestorJumps;

  public RoutineManager.AncestorJumps ancestorJumps() {
    if (ancestorJumps == null)
      ancestorJumps = routineManager.ancestorJumps(symbolicExecutionAdapter.getStackAnalyzer());
    return ancestorJumps;
  }

  /** The code at the address runs in the emulator: the program rewrites the instruction, or a byte of it other than an operand. */
  public boolean runsInTheEmulator(int address) {
    com.fpetrola.z80.routines.CodeVersions versions = symbolicExecutionAdapter.getStackAnalyzer().codeVersions;
    com.fpetrola.z80.instructions.types.Instruction instruction = routineManager.getInstructionAt(address);
    java.util.Set<Integer> operands = com.fpetrola.z80.routines.CodeVersions.operandOffsets(instruction);
    return !versions.instructionVersions(address).isEmpty() || java.util.stream.IntStream.range(0, instruction.getLength()).anyMatch(i -> versions.mutant().contains(address + i) && !operands.contains(i));
  }

  /** Where code the emulator runs jumps or calls. */
  public java.util.Set<Integer> emulatedTargets() {
    if (emulatedTargets == null)
      emulatedTargets = emulatedSites().map(site -> RoutineManager.fixedJumpTarget(routineManager.getInstructionAt(site))).filter(target -> target != -1).collect(java.util.stream.Collectors.toCollection(java.util.TreeSet::new));
    return emulatedTargets;
  }

  private java.util.stream.Stream<Integer> emulatedSites() {
    return routineManager.getRoutines().stream().flatMap(routine -> java.util.stream.IntStream.rangeClosed(routine.getStartAddress(), routine.getEndAddress()).filter(address -> routine.contains(address) && routineManager.getInstructionAt(address) != null && runsInTheEmulator(address)).boxed());
  }

  /** What code outside the routine goes to by address inside it: the targets of code the emulator runs, of jumps through a register and RETs of other routines, and where their simulated calls go on; the routine's own go to their labels. */
  public java.util.Set<Integer> jumpedToFromOutside(com.fpetrola.z80.routines.Routine routine) {
    java.util.Set<Integer> targets = new java.util.HashSet<>(emulatedTargets());
    com.fpetrola.z80.transformations.StackAnalyzer stackAnalyzer = symbolicExecutionAdapter.getStackAnalyzer();
    stackAnalyzer.dynamicInvocation.entries().stream().filter(jump -> !routine.contains(jump.getKey())).forEach(jump -> targets.add(jump.getValue()));
    stackAnalyzer.getSimulatedCallsPcs().stream().filter(site -> !routine.contains(site)).flatMap(site -> stackAnalyzer.dataOnTopAt.get(site).stream()).forEach(push -> targets.addAll(stackAnalyzer.pushedValues.get(push)));
    return targets;
  }

  /** Where the run time enters translated code by address (runTranslated): its own entries, where code the emulator runs calls (where it jumps, the site goes on itself), what follows virtual pops and dropped returns, and the landings of the routines it enters or leaves calls without a frame in, the only ones no live frame may be left to catch. */
  public java.util.Set<Integer> enteredByAddress() {
    if (enteredByAddress == null) {
      com.fpetrola.z80.transformations.StackAnalyzer stackAnalyzer = symbolicExecutionAdapter.getStackAnalyzer();
      java.util.Set<com.fpetrola.z80.routines.Routine> outermost = java.util.stream.Stream.concat(routineManager.runTimeEntries.stream(), stackAnalyzer.callsLeftWithoutFrame.stream()).map(routineManager::findRoutineAt).filter(java.util.Objects::nonNull).map(routineManager::topParent).collect(java.util.stream.Collectors.toSet());
      enteredByAddress = new java.util.HashSet<>(routineManager.runTimeEntries);
      emulatedSites().flatMap(site -> java.util.stream.Stream.concat(java.util.stream.Stream.of(routineManager.getInstructionAt(site)), stackAnalyzer.codeVersions.instructionVersions(site).stream().map(bytes -> stackAnalyzer.codeVersions.decode(site, bytes)))).forEach(instruction -> instruction.accept(new com.fpetrola.z80.base.InstructionVisitor<>() {
        public boolean visitingCall(com.fpetrola.z80.instructions.impl.Call call) {
          return enteredByAddress.add(call.getJumpAddress());
        }
      }));
      routineManager.getRoutines().forEach(routine -> {
        if (outermost.contains(routineManager.topParent(routine)))
          enteredByAddress.addAll(routineManager.landingsOf(routine, stackAnalyzer, ancestorJumps()));
        enteredByAddress.addAll(routine.getReturnPointsDropped().values());
        routine.getVirtualPop().values().forEach(pop -> enteredByAddress.add(routineManager.addressAfter(pop)));
      });
    }
    return enteredByAddress;
  }

  public BytecodeGenerationContext(RoutineManager routineManager, ClassMaker classMaker, Register pc1, SymbolicExecutionAdapter symbolicExecutionAdapter, GameData gameData, boolean direct) {
    this.routineManager = routineManager;
    this.cm = classMaker;
    this.pc = pc1;
    this.symbolicExecutionAdapter = symbolicExecutionAdapter;
    this.gameData = gameData;
    this.methods = new HashMap<>();
    this.direct = direct;
  }
}