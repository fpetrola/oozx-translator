/*
 *
 *  * Copyright (c) 2023-2025 Fernando Damian Petrola
 *  *
 *  * This program is free software: you can redistribute it and/or modify
 *  * it under the terms of the GNU General Public License as published by
 *  * the Free Software Foundation, either version 3 of the License, or
 *  * (at your option) any later version.
 *  *
 *  * This program is distributed in the hope that it will be useful,
 *  * but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  * GNU General Public License for more details.
 *  *
 *  * You should have received a copy of the GNU General Public License
 *  * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 *
 */

package com.fpetrola.z80.transformations;

import com.fpetrola.z80.base.InstructionVisitor;
import com.fpetrola.z80.cpu.InstructionExecutor;
import com.fpetrola.z80.cpu.State;
import com.fpetrola.z80.instructions.impl.*;
import com.fpetrola.z80.instructions.types.Instruction;
import com.fpetrola.z80.memory.MemoryWriteListener;
import com.fpetrola.z80.memory.MemoryReadListener;
import com.fpetrola.z80.opcodes.references.ImmutableOpcodeReference;
import com.fpetrola.z80.opcodes.references.IndirectMemory16BitReference;
import com.fpetrola.z80.opcodes.references.Memory16BitReference;
import com.fpetrola.z80.opcodes.references.OpcodeReference;
import com.fpetrola.z80.registers.Register;
import com.fpetrola.z80.registers.RegisterName;
import com.fpetrola.z80.routines.CodeVersions;
import com.fpetrola.z80.routines.Space;
import com.fpetrola.z80.se.StackListener;
import com.fpetrola.z80.spy.ExecutionListener;
import org.apache.commons.collections4.MultiValuedMap;
import org.apache.commons.collections4.multimap.HashSetValuedHashMap;

import java.util.*;
import java.util.function.Function;

import static com.fpetrola.z80.registers.RegisterName.SP;

public class StackAnalyzer implements java.io.Serializable {
  public record Entry(int value, int pc, boolean returnAddress) implements java.io.Serializable {
  }

  private transient State state;
  private transient Function<StackListener, Boolean> lastEvent;
  private boolean initialized;
  private transient StackAsRepositoryState stackAsRepository = new StackAsRepositoryState();
  private transient StackListener stackListener;
  public MultiValuedMap<Integer, Integer> dynamicInvocation = new HashSetValuedHashMap<>();
  public final Map<Integer, Integer> callContinuations = new HashMap<>();
  public final MultiValuedMap<Integer, Integer> shiftedReturns = new HashSetValuedHashMap<>();
  public final MultiValuedMap<Integer, Integer> dataConsumedBy = new HashSetValuedHashMap<>();
  public final MultiValuedMap<Integer, Integer> dataOnTopAt = new HashSetValuedHashMap<>();
  public final MultiValuedMap<Integer, Integer> poppedCallSites = new HashSetValuedHashMap<>();
  public final MultiValuedMap<Integer, Integer> returnsConsumedBy = new HashSetValuedHashMap<>();
  public final MultiValuedMap<Integer, Integer> pushedValues = new HashSetValuedHashMap<>();
  public final MultiValuedMap<Integer, Integer> calledThrough = new HashSetValuedHashMap<>();
  public final Set<Integer> jumpTableSites = new HashSet<>(), recordedPops = new HashSet<>(), recordedResets = new HashSet<>(), pushesTakenByPops = new HashSet<>(), returnsPutBack = new HashSet<>(), startingStackReturns = new HashSet<>(), startingStackPops = new HashSet<>();
  /** The PUSH that put a return back, with that return: the exploration takes the push of that word for that return even when it got there without the POP. */
  public final Map<Integer, Entry> pushesPuttingBack = new HashMap<>();
  /** What records a return pushed back, still on the stack, as put back: a RET that returns through it runs it. */
  private final transient Map<Entry, Runnable> pushedBack = new IdentityHashMap<>();
  private final Set<Integer> jumpingFar = new HashSet<>();
  public final Map<Integer, Integer> stackSwitches = new HashMap<>();
  private static final int ANOTHER_STACK_DISTANCE = 2000;
  private transient int[] leaving, reentered;
  private final transient Map<Integer, int[]> leftStacks = new HashMap<>();
  private transient int switchHomeSp = -1, lastStorePlace = -1;
  private final Set<Integer> raisesAnotherStack = new HashSet<>();
  private transient boolean callSinceLoad;
  /** How the frame a RET closes left an inner frame behind without its RET: a POP took the inner call's return, the inner call is still pending after a stack reset, or a reset left a stack the recording never saw being pushed. */
  public enum Abandon {POPPED_RETURN, INNER_CALL_PENDING, UNKNOWN_STACK}

  /** closedCall: the call whose frame the RET closes; abandonedCall: the inner call whose return a POP took. */
  public record AbandoningRet(int sp, Abandon how, int closedCall, int abandonedCall) implements java.io.Serializable {
  }

  public final MultiValuedMap<Integer, AbandoningRet> abandoningRets = new HashSetValuedHashMap<>();
  public final MultiValuedMap<Integer, Integer> returnSlots = new HashSetValuedHashMap<>();
  /** Who learns these facts: the recording, a fork running a branch the recording never took, or the symbolic execution on its own; only the first two collect. */
  public enum Source {RECORDING, FORK, EXPLORATION}

  private Source source = Source.EXPLORATION;
  private boolean learnedFromRecording;
  public CodeVersions codeVersions = new CodeVersions();
  private int pcValue;
  private int stackResetTo = -1, interruptDroppedTo = -1, stackLoadedTo = -1;
  private boolean returnsDropped;
  public boolean knowsWholeStack = true;
  private final transient List<Integer> simulatedRets = new ArrayList<>();
  private final transient List<Integer> simulatedCallsPcs = new ArrayList<>();
  private final transient Entry[] entries = new Entry[0x10000];
  private final transient Map<Integer, Entry> consumedReturns = new HashMap<>();
  private transient PoppedReturn lastPoppedReturn, lastReturn;
  private final transient Map<Integer, PoppedReturn> poppedBeforeInterrupt = new HashMap<>();
  private record PoppedReturn(int slot, Entry entry, int pop, Runnable pushedBackBefore) {}
  public record Frame(int callSite, Frame enclosing) {
  }

  private final transient TreeMap<Integer, Frame> frames = new TreeMap<>();
  /** Frames one of whose inner calls had its return taken by a POP, with that call: the RET that closes the frame abandoned it. */
  private final transient Map<Frame, Integer> poppedInside = new IdentityHashMap<>();
  private final transient Frame[] depthDependentSlots = new Frame[0x10000];
  /** How many of a slot's returnSlots a POP over an interrupt already added to layoutCallSites, and the push each instruction last found on top: the facts are sets, so adding again changes nothing. */
  private final transient int[] slotsAdded = new int[0x10000], lastTopAt = new int[0x10000];
  private final transient BitSet stackWritten = new BitSet(0x10000), interruptsPending = new BitSet(0x10000);
  private int lowestObservedStackSlot = 0x10000;
  private final transient MemoryWriteListener forgetOverwritten = (address, value) -> {
    entries[address] = entries[address - 1 & 0xffff] = null;
    depthDependentSlots[address] = depthDependentSlots[address - 1 & 0xffff] = null;
    stackWritten.clear(address);
    interruptsPending.clear(address);
  };
  public final Set<Integer> layoutCallSites = new HashSet<>();
  /** Calls still pending when an interrupt handler dropped the interrupted address and returned below it: Java throws every frame away there, and their returns are reached by address. */
  public final Set<Integer> callsLeftWithoutFrame = new HashSet<>();
  private int spLoadedFrom = -1;
  private boolean readingStack;
  private final transient MemoryReadListener readByAddress = (address, value, fetching) -> {
    if (collecting() && fetching == 0 && !readingStack && (address - spLoadedFrom & 0xffff) > 1) {
      for (Frame frame = depthDependentSlots[address] != null ? depthDependentSlots[address] : depthDependentSlots[address - 1 & 0xffff]; frame != null; frame = frame.enclosing())
        layoutCallSites.add(frame.callSite());
      if (stackWritten.get(address))
        observeStackFrom(address - 1 & 0xffff);
    }
  };

  public boolean observesStackLayout() {
    return lowestObservedStackSlot < 0x10000;
  }

  /** The call site an accepted interrupt stands for in the stack facts. */
  public static final int INTERRUPT = -2;

  public void interrupted() {
    int sp = state.getRegisterSP().read();
    if (collecting()) {
      returnSlots.put(sp, INTERRUPT);
      if (sp >= lowestObservedStackSlot)
        layoutCallSites.add(INTERRUPT);
    }
    stackWritten.set(sp, sp + 2);
    interruptsPending.set(sp);
    if (lastPoppedReturn != null)
      poppedBeforeInterrupt.put(sp, lastPoppedReturn);
    lastPoppedReturn = null;
  }

  /** Stack bytes read by address come from whichever calls were stacked above them when written: every call whose return went there keeps it. */
  private void observeStackFrom(int slot) {
    if (slot < lowestObservedStackSlot) {
      lowestObservedStackSlot = slot;
      returnSlots.entries().stream().filter(e -> e.getKey() >= slot).forEach(e -> layoutCallSites.add(e.getValue()));
    }
  }

  public StackAnalyzer(State state) {
    Arrays.fill(lastTopAt, -1);
    reset(state);
  }

  public StackAnalyzer learning(Source source) {
    this.source = source;
    initialized = false;
    return this;
  }

  private boolean collecting() {
    return source != Source.EXPLORATION;
  }

  public List<Integer> getSimulatedCallsPcs() {
    return simulatedCallsPcs;
  }

  public void reset(State state) {
    if (this.state != null) {
      this.state.getMemory().removeMemoryWriteListener(forgetOverwritten);
      this.state.getMemory().removeMemoryReadListener(readByAddress);
    }
    this.state = state;
    if (state != null) {
      state.getMemory().addMemoryWriteListener(forgetOverwritten);
      state.getMemory().addMemoryReadListener(readByAddress);
    }
    Arrays.fill(entries, null);
    consumedReturns.clear();
    lastEvent = null;
    stackAsRepository = new StackAsRepositoryState();
    pcValue = -1;
    initialized = false;
  }


  private int placeOf(Object reference) {
    int[] memory = state.getMemory().getData();
    if (reference instanceof IndirectMemory16BitReference indirect && indirect.getTarget() instanceof Memory16BitReference operand)
      return memory[Space.address(pcValue + operand.getDelta())] | memory[Space.address(pcValue + operand.getDelta() + 1)] << 8;
    if (reference instanceof Memory16BitReference operand)
      return Space.next(pcValue, operand.getDelta());
    return -1;
  }

  private void confirmSwitch(int[] left) {
    stackSwitches.put(left[3], left[0]);
    abandoningRets.remove(left[3]);
    shiftedReturns.remove(left[3]);
    returnsConsumedBy.remove(left[3]);
    dataConsumedBy.remove(left[3]);
    if (collecting())
      dynamicInvocation.put(left[3], left[4]);
  }

  public int homeStackPointer() {
    return switchHomeSp;
  }

  public RegisterName trampolineRegister(int address) {
    int opcode = state.getMemory().read(address, 0);
    if (opcode == 0xE9)
      return RegisterName.HL;
    if ((opcode == 0xDD || opcode == 0xFD) && state.getMemory().read(Space.address(address + 1), 0) == 0xE9)
      return opcode == 0xDD ? RegisterName.IX : RegisterName.IY;
    return null;
  }

  public void forgetStack() {
    Arrays.fill(entries, null);
    consumedReturns.clear();
    lastEvent = null;
    stackAsRepository = new StackAsRepositoryState();
    leftStacks.clear();
    leaving = reentered = null;
    lastStorePlace = -1;
  }

  public void init() {
    int start = state.getRegisterSP().read();
    for (int address = Math.max(start - 18, 0); address < Math.min(start + 20, 0xffff); address += 2) {
      int value = state.getMemory().read16Bits(address);
      if (value > 23296)
        entries[address] = new Entry(value, -1, true);
    }
    initialized = true;
  }

  public record Saved(Entry[] window, Map<Integer, Entry> consumedReturns) {
  }

  public Saved copyEntries(int from, int length) {
    return new Saved(Arrays.copyOfRange(entries, from, from + length), new HashMap<>(consumedReturns));
  }

  public void restoreEntries(int from, Saved saved) {
    System.arraycopy(saved.window(), 0, entries, from, saved.window().length);
    consumedReturns.clear();
    consumedReturns.putAll(saved.consumedReturns());
  }

  private Entry entryAtSp() {
    return entries[state.getRegisterSP().read()];
  }

  public void beforeExecution(Instruction instruction) {
    pcValue = state.getPc().read();
    if (!initialized)
      init();
    lastEvent = null;
    spLoadedFrom = -1;
    readingStack = instruction instanceof Pop || instruction instanceof Ret || instruction instanceof Ex ex && !(ex.getTarget() instanceof Register);
    Entry top = entryAtSp();
    if (top != null && !top.returnAddress() && top.pc() != -1 && lastTopAt[pcValue] != top.pc())
      dataOnTopAt.put(pcValue, lastTopAt[pcValue] = top.pc());
    instruction.accept(before);
    if (lastEvent != null && stackListener != null)
      lastEvent.apply(stackListener);
  }

  private final transient InstructionVisitor<Void> before = new InstructionVisitor<>() {
    public void visitEx(Ex ex) {
      if (readingStack)
        takeReturn(state.getRegisterSP().read());
    }

    public void visitingPop(Pop pop) {
      int sp = state.getRegisterSP().read();
      if (interruptsPending.get(sp))
        interruptDroppedTo = sp + 2 & 0xffff;
      interruptsPending.clear(sp);
      if (collecting() && returnSlots.get(sp).contains(INTERRUPT)) {
        layoutCallSites.add(INTERRUPT);
        Collection<Integer> interrupted = returnSlots.get(sp + 2 & 0xffff);
        if (slotsAdded[sp + 2 & 0xffff] != interrupted.size())
          layoutCallSites.addAll(interrupted);
        slotsAdded[sp + 2 & 0xffff] = interrupted.size();
      }
      Entry entry = entryAtSp();
      if (collecting() && entry != null && !entry.returnAddress() && entry.pc() != -1) {
        recordedPops.add(pcValue);
        pushesTakenByPops.add(entry.pc());
      }
      if (entry != null && entry.returnAddress() && entry.pc() != -1 && !returnsPutBack.contains(pcValue) && (!recordedPops.contains(pcValue) || poppedCallSites.containsValue(pcValue)))
        lastEvent = l -> l.returnAddressPopped(pcValue, entry.value(), entry.pc());
    }

    public boolean visitingJP(JP jp) {
      if (jp.getPositionOpcodeReference() instanceof Register register) {
        int jumpAddress = register.read();
        int consumedSlot = state.getRegisterSP().read() - 2 & 0xffff;
        if (consumedReturns.containsKey(consumedSlot) && returningShifted(jp, jumpAddress, consumedReturns.get(consumedSlot))) {
          consumedReturns.remove(consumedSlot);
          return true;
        }
        addDynamicInvocationData(jumpAddress);
        Entry caller = entryAtSp();
        if (collecting() && caller != null && caller.returnAddress() && state.getMemory().read16Bits(Space.address(caller.pc() + 1)) == pcValue)
          calledThrough.put(caller.pc(), jumpAddress);
        int sp = state.getRegisterSP().read();
        if (sp >= 16384) {
          Entry entry = entries[sp];
          int top = state.getMemory().read16Bits(sp);
          if (entry != null && !entry.returnAddress() && Math.abs(top - pcValue) < 20) {
            lastEvent = l -> l.simulatedCall(pcValue, jumpAddress, getInvocationsSet(pcValue), top);
            simulatedCallsPcs.add(pcValue);
            simulatedRets.add(top);
          }
          return true;
        }
      }
      return false;
    }

    public void visitingLd(Ld ld) {
      ImmutableOpcodeReference source = ld.getSource();
      OpcodeReference target = ld.getTarget();
      if (source instanceof Register register && register.getName().equals(SP.name()))
        lastStorePlace = placeOf(target);

      if (target instanceof Register register && register.getName().equals(SP.name())) {
        int place = placeOf(source);
        spLoadedFrom = place;
        int newSpAddress = source.read();
        int oldSpAddress = register.read();
        int[] left = place == -1 ? null : leftStacks.remove(place);
        reentered = left != null && left[3] != -1 ? left : null;
        boolean saved = lastStorePlace != -1, repointing = saved && place != lastStorePlace;
        stackLoadedTo = place == -1 ? newSpAddress : -1;
        leaving = collecting() && repointing ? new int[]{pcValue, lastStorePlace, newSpAddress, -1, -1} : null;
        lastStorePlace = -1;
        callSinceLoad = false;
        if (stackSwitches.containsValue(pcValue)) {
          switchHomeSp = oldSpAddress;
          return;
        }
        if (distance(oldSpAddress, newSpAddress) > ANOTHER_STACK_DISTANCE) {
          if (saved || stackAsRepository.active)
            usingStackAsRepository(newSpAddress, oldSpAddress);
          stackResetTo = newSpAddress;
          returnsDropped = false;
        } else if (distance(oldSpAddress, newSpAddress) < 200 && !repointing) {
          droppingReturnAddresses(oldSpAddress, newSpAddress, place);
        }
      }
    }

    private void droppingReturnAddresses(int oldSpAddress, int newSpAddress, int place) {
      if (collecting() && newSpAddress > oldSpAddress && place == Space.next(pcValue, 1)) {
        if (framesFarAbove(newSpAddress) || raisesAnotherStack.contains(pcValue)) {
          raisesAnotherStack.add(pcValue);
          recordedResets.remove(pcValue);
        } else
          recordedResets.add(pcValue);
      }
      Entry dropped = java.util.stream.IntStream.iterate(oldSpAddress, address -> address < newSpAddress, address -> address + 2).mapToObj(address -> entries[address]).filter(entry -> entry != null && entry.returnAddress() && entry.pc() != -1).reduce((first, last) -> last).orElse(null);
      if (dropped != null) {
        stackResetTo = newSpAddress;
        returnsDropped = true;
        lastEvent = l -> l.droppingReturnValues(pcValue, newSpAddress, oldSpAddress, dropped);
      }
      int interrupt = interruptsPending.nextSetBit(oldSpAddress);
      if (interrupt != -1 && interrupt < newSpAddress)
        interruptDroppedTo = newSpAddress;
    }

    private void usingStackAsRepository(int newSpAddress, int oldSpAddress) {
      if (!stackAsRepository.active) {
        stackAsRepository.active = true;
        stackAsRepository.lastSP = oldSpAddress;
        lastEvent = l -> l.beginUsingStackAsRepository(pcValue, newSpAddress, oldSpAddress);
      } else if (distance(newSpAddress, stackAsRepository.lastSP) < 200) {
        int restoredSP = stackAsRepository.lastSP;
        lastEvent = l -> l.endUsingStackAsRepository(pcValue, restoredSP, oldSpAddress);
        stackAsRepository.clear();
      }
    }

    public boolean visitingRet(Ret ret) {
      if (endsAnInterrupt(ret, state.getRegisterSP().read()))
        return false;
      if (collecting() && !ret.getCondition().conditionMet(ret))
        return true;
      lastStorePlace = -1;
      if (leaving != null && leaving[3] == -1 && !callSinceLoad && state.getRegisterSP().read() == leaving[2]) {
        int[] memory = state.getMemory().getData();
        leaving[3] = pcValue;
        leaving[4] = memory[leaving[2]] | memory[leaving[2] + 1 & 0xffff] << 8;
        leftStacks.put(leaving[1], leaving);
        leaving = null;
        if (reentered != null)
          confirmSwitch(reentered);
        reentered = null;
      }
      if (stackSwitches.containsKey(pcValue))
        return true;
      Entry entry = entryAtSp();
      boolean afterStackReset = state.getRegisterSP().read() == stackResetTo, interruptDropped = state.getRegisterSP().read() == interruptDroppedTo, onLoadedStack = state.getRegisterSP().read() == stackLoadedTo;
      stackResetTo = stackLoadedTo = -1;
      if (interruptDropped)
        interruptDroppedTo = -1;
      Frame closed = frames.get(state.getRegisterSP().read());
      Integer popped = entry != null && entry.returnAddress() && closed != null && isLive(state.getRegisterSP().read(), closed) ? poppedInside.remove(closed) : null;
      boolean returning = entry != null && entry.returnAddress();
      Abandon how = returning && (abandonsInnerCall(state.getRegisterSP().read()) || interruptDropped) ? Abandon.INNER_CALL_PENDING : returning && popped != null ? Abandon.POPPED_RETURN
          : afterStackReset && !returnsDropped && entry == null && knowsWholeStack ? Abandon.UNKNOWN_STACK : null;
      if (collecting() && how != null)
        abandoningRets.put(pcValue, new AbandoningRet(state.getRegisterSP().read(), how, entry == null ? -1 : entry.pc(), how == Abandon.POPPED_RETURN ? popped : -1));
      if (collecting() && interruptDropped)
        Arrays.stream(entries, state.getRegisterSP().read(), 0x10000).filter(pending -> pending != null && pending.returnAddress() && pending.pc() >= 0).map(Entry::pc).forEach(site -> {
          callsLeftWithoutFrame.add(site);
          layoutCallSites.add(site);
        });
      if (entry == null && knowsWholeStack && (afterStackReset || collecting() && onLoadedStack))
        jumpingUsingRet(ret, state.getMemory().read16Bits(state.getRegisterSP().read()), null);
      else if (entry == null)
        lastEvent = l -> l.returningToUnknownAddress(pcValue);
      else if (!entry.returnAddress() && !simulatedRets.contains(entry.value()))
        jumpingUsingRet(ret, entry.value(), consumedReturns.get(state.getRegisterSP().read()));
      return true;
    }
  };

  private void jumpingUsingRet(Ret ret, int target, Entry consumedReturn) {
    if (consumedReturn != null && returningShifted(ret, target, consumedReturn))
      return;
    addDynamicInvocationData(target);
    Set<Integer> targets = getInvocationsSet(pcValue);
    if (!targets.isEmpty())
      lastEvent = l -> l.jumpUsingRet(ret, pcValue, targets);
  }

  /** A jump with a call's return taken goes on past the call's inline data when it lands near the return; a call whose taken return also jumps far (Movie E894: E909 and E9EF) is a jump table. */
  private boolean returningShifted(Instruction instruction, int target, Entry consumedReturn) {
    boolean near = (target - consumedReturn.value() & 0xffff) < 256;
    if (collecting() && !near && jumpingFar.add(consumedReturn.pc()) && callContinuations.containsKey(consumedReturn.pc()))
      jumpTableAt(consumedReturn.pc());
    Integer continuation = collecting() ? (near ? target : null) : callContinuations.get(consumedReturn.pc());
    if (continuation == null || !learnContinuation(pcValue, consumedReturn.pc(), continuation))
      return false;
    if (consumedReturn.pc() == -1)
      addDynamicInvocationData(continuation);
    lastEvent = l -> l.returnShifted(instruction, pcValue, continuation, consumedReturn.pc());
    return true;
  }

  private boolean learnContinuation(int returnPc, int callSite, int continuation) {
    Integer known = callContinuations.get(callSite);
    if (known != null && known != continuation || collecting() && returnsConsumedBy.containsValue(callSite) || jumpingFar.contains(callSite))
      jumpTableAt(callSite);
    if (jumpTableSites.contains(callSite))
      return false;
    callContinuations.put(callSite, continuation);
    shiftedReturns.put(returnPc, callSite);
    return true;
  }

  private void jumpTableAt(int callSite) {
    if (!jumpTableSites.add(callSite))
      return;
    Integer known = callContinuations.remove(callSite);
    shiftedReturns.entries().stream().filter(e -> e.getValue() == callSite).toList().forEach(e -> {
      shiftedReturns.removeMapping(e.getKey(), e.getValue());
      shiftedReturns.removeMapping(e.getKey(), -1);
      if (known != null)
        dynamicInvocation.put(e.getKey(), known);
    });
  }

  private void addDynamicInvocationData(int address) {
    if (collecting() && (address >= 16384 || pcValue < 16384))
      dynamicInvocation.put(pcValue, address);
  }

  private int distance(int oldSpAddress, int newSpAddress) {
    return Math.abs(oldSpAddress - newSpAddress);
  }

  private final transient InstructionVisitor<Void> after = new InstructionVisitor<>() {
    public boolean visitingCall(Call call) {
      if (call.getNextPC() != -1)
        remember(true);
      return true;
    }

    public void visitPush(Push push) {
      remember(false);
    }

    public void visitingLd(Ld ld) {
      if (lastStorePlace != -1 && ld.getSource() instanceof Register register && register.getName().equals(SP.name()))
        dependsOnDepth(lastStorePlace, enclosingFrame(register.read()));
    }

    public void visitEx(Ex ex) {
      if (!(ex.getTarget() instanceof Register))
        remember(false);
    }

    public boolean visitingRet(Ret ret) {
      int nextPC = ret.getNextPC();
      if (nextPC != -1)
        lastPoppedReturn = poppedBeforeInterrupt.remove(poppedSlot());
      interruptsPending.clear(poppedSlot());
      if (endsAnInterrupt(ret, poppedSlot()) || nextPC == -1 || stackSwitches.containsKey(pcValue))
        return false;
      Entry consumedReturn = consumedReturns.get(poppedSlot());
      Entry entry = entries[poppedSlot()];
      entries[poppedSlot()] = null;
      if (entry != null && entry.returnAddress()) {
        tookReturn(entry, nextPC);
        lastReturn = new PoppedReturn(poppedSlot(), entry, pcValue, pushedBackBefore(entry));
        lastReturn.pushedBackBefore().run();
        if (collecting() && callContinuations.containsKey(entry.pc()))
          jumpTableAt(entry.pc());
      }
      if (entry != null && !entry.returnAddress()) {
        if (entry.pc() != -1 && (collecting() || !learnedFromRecording))
          dataConsumedBy.put(pcValue, entry.pc());
        consumedReturns.remove(poppedSlot());
        if (!simulatedRets.contains(nextPC))
          jumpingUsingRet(ret, nextPC, consumedReturn);
      }
      return true;
    }

    public void visitingPop(Pop pop) {
      takeReturn(poppedSlot());
    }

    /** Stepping SP back onto the return the last RET took, still in memory, leaves it on top for the code jumped back into, whose RET takes it (Movie FEAE DEC SP; DEC SP; JP NC,FAFC): a push of that word, and the call that left it there pushes it in Java. */
    public void visitingDec16(Dec16 dec16) {
      int sp = state.getRegisterSP().read();
      if (lastReturn != null && lastReturn.slot() == sp && lastReturn.entry().value() == state.getMemory().read16Bits(sp) && dec16.getTarget() instanceof Register register && register.getName().equals(SP.name())) {
        if (collecting())
          layoutCallSites.add(lastReturn.entry().pc());
        lastReturn = null;
        remember(false);
      }
    }

    private int poppedSlot() {
      return state.getRegisterSP().read() - 2 & 0xFFFF;
    }
  };

  /** A RET took a return: the call that pushed it, and where it went when the word was on the stack the recording started with. */
  private void tookReturn(Entry entry, int target) {
    returnsConsumedBy.put(pcValue, entry.pc());
    if (entry.pc() == -1 && entry.value() == target && source == Source.RECORDING)
      startingStackReturns.add(target);
  }

  /** A POP, or an exchange with the top (Movie F74A EX (SP),IX), takes the word at the slot. */
  private void takeReturn(int slot) {
    Entry entry = entries[slot];
    entries[slot] = null;
    if (entry != null && entry.returnAddress()) {
      consumedReturns.put(slot, entry);
      lastPoppedReturn = new PoppedReturn(slot, entry, pcValue, pushedBackBefore(entry));
      if (entry.pc() != -1)
        poppedCallSites.put(entry.pc(), pcValue);
      else if (source == Source.RECORDING)
        startingStackPops.add(pcValue);
      Frame popped = frames.get(slot);
      if (popped != null && popped.enclosing() != null && popped.callSite() == entry.pc())
        poppedInside.put(popped.enclosing(), entry.pc());
    }
  }

  private void remember(boolean returnAddress) {
    callSinceLoad |= returnAddress;
    int sp = state.getRegisterSP().read();
    Entry entry = new Entry(state.getMemory().read16Bits(sp), state.getPc().read(), returnAddress);
    entries[sp] = returnAddress ? entry : returnPutBack(entry, sp);
    if (returnAddress && collecting())
      returnSlots.put(sp, entry.pc());
    if (!returnAddress)
      pushedValues.put(entry.pc(), entry.value());
    if (returnAddress) {
      consumedReturns.remove(sp - 2 & 0xffff);
      lastPoppedReturn = null;
    }
    if (returnAddress && entry.pc() != -1)
      frames.put(sp, new Frame(entry.pc(), enclosingFrame(sp + 2)));
    if (!stackAsRepository.active)
      stackWritten.set(sp, sp + 2);
    if (returnAddress && collecting() && entry.pc() != -1 && sp >= lowestObservedStackSlot)
      layoutCallSites.add(entry.pc());
  }

  /** A PUSH of the return address the last POP took, with no call or return since (an interrupt in between is neither: Sir Fred 6A70-6A73), where it took it or below (with what was pushed since under it: Turbo Esprit A79E-A7A3), puts that return back, and that POP took no return, when a RET then returns through it: Sir Fred 5E40-5E42, whose return a later POP may take for good instead. A return pushed back that only a POP takes again was kept as a register is (Sir Fred CC65-CC6B): the first POP took it for good. */
  private Entry returnPutBack(Entry pushed, int sp) {
    if (lastPoppedReturn == null || (lastPoppedReturn.slot() - sp & 0xffff) >= 0x8000 || lastPoppedReturn.entry().value() != pushed.value())
      return !collecting() && pushesPuttingBack.containsKey(pushed.pc()) && pushesPuttingBack.get(pushed.pc()).value() == pushed.value() ? pushesPuttingBack.get(pushed.pc()) : pushed;
    PoppedReturn taken = lastPoppedReturn;
    pushedBack.put(taken.entry(), () -> {
      taken.pushedBackBefore().run();
      returnsPutBack.add(taken.pop());
      pushesPuttingBack.put(pushed.pc(), taken.entry());
    });
    return taken.entry();
  }

  /** RETN and RETI go back to what an interrupt interrupted, which is no return of a call, unless a call's return is what they find: a handler that restores the stack of the call it ends (Bomb Jack C46A LD SP,(F800); RETI). */
  private boolean endsAnInterrupt(Ret ret, int slot) {
    Entry found = entries[slot];
    return ret instanceof RetN && (found == null || !found.returnAddress() || found.pc() == -1);
  }

  private Runnable pushedBackBefore(Entry entry) {
    return Optional.ofNullable(pushedBack.remove(entry)).orElse(() -> {});
  }

  private Frame enclosingFrame(int from) {
    for (var frame = frames.ceilingEntry(from); frame != null; frame = frames.ceilingEntry(frame.getKey() + 1)) {
      if (isLive(frame.getKey(), frame.getValue()))
        return frame.getValue();
      frames.remove(frame.getKey());
    }
    return null;
  }

  /** The nearest live frame lies far above: the stack moved there is another one, such as data read through POP (Movie F4EF), and raising it drops none of the frames, whatever other runs of the site find. */
  private boolean framesFarAbove(int sp) {
    return frames.tailMap(sp).entrySet().stream().filter(frame -> isLive(frame.getKey(), frame.getValue())).findFirst().filter(frame -> distance(sp, frame.getKey()) > ANOTHER_STACK_DISTANCE).isPresent();
  }

  private boolean isLive(int slot, Frame frame) {
    Entry entry = entries[slot];
    return entry != null && entry.returnAddress() && entry.pc() == frame.callSite();
  }

  /** The return at that slot belongs to a call that still has a call of its own pending, on whatever stack it was made. */
  private boolean abandonsInnerCall(int slot) {
    Frame consumed = frames.get(slot);
    return consumed != null && frames.entrySet().stream().anyMatch(frame -> frame.getValue().enclosing() == consumed && isLive(frame.getKey(), frame.getValue()));
  }

  private void dependsOnDepth(int slot, Frame enclosing) {
    if (collecting() && !stackAsRepository.active && enclosing != null)
      depthDependentSlots[slot] = enclosing;
  }

  public boolean returnPoppedBelow(int sp) {
    return consumedReturns.containsKey(sp - 2 & 0xffff);
  }

  public void forgetLearned() {
    dynamicInvocation.clear();
    stackSwitches.clear();
    leftStacks.clear();
    leaving = reentered = null;
    lastStorePlace = -1;
    callContinuations.clear();
    java.util.stream.Stream.of(shiftedReturns, dataConsumedBy, dataOnTopAt, poppedCallSites, returnsConsumedBy, pushedValues, calledThrough, returnSlots, abandoningRets).forEach(MultiValuedMap::clear);
    java.util.stream.Stream.of(jumpTableSites, returnsPutBack, pushesTakenByPops, recordedResets, raisesAnotherStack, recordedPops, startingStackReturns, startingStackPops, layoutCallSites, callsLeftWithoutFrame).forEach(Set::clear);
    pushesPuttingBack.clear();
    jumpingFar.clear();
    poppedBeforeInterrupt.clear();
    simulatedCallsPcs.clear();
    simulatedRets.clear();
    frames.clear();
    poppedInside.clear();
    Arrays.fill(depthDependentSlots, null);
    Arrays.fill(slotsAdded, 0);
    Arrays.fill(lastTopAt, -1);
    stackWritten.clear();
    lowestObservedStackSlot = 0x10000;
    learnedFromRecording = false;
    codeVersions = new CodeVersions();
  }

  public void learnFrom(StackAnalyzer recorded) {
    learnedFromRecording = true;
    codeVersions.addAll(recorded.codeVersions);
    dynamicInvocation.putAll(recorded.dynamicInvocation);
    recorded.jumpTableSites.forEach(this::jumpTableAt);
    recorded.shiftedReturns.entries().forEach(e -> learnContinuation(e.getKey(), e.getValue(), recorded.callContinuations.get(e.getValue())));
    recordedPops.addAll(recorded.recordedPops);
    startingStackReturns.addAll(recorded.startingStackReturns);
    startingStackPops.addAll(recorded.startingStackPops);
    recorded.recordedResets.stream().filter(reset -> !codeVersions.isVersioned(reset)).forEach(recordedResets::add);
    raisesAnotherStack.addAll(recorded.raisesAnotherStack);
    recordedResets.removeAll(raisesAnotherStack);
    pushesTakenByPops.addAll(recorded.pushesTakenByPops);
    returnsPutBack.addAll(recorded.returnsPutBack);
    pushesPuttingBack.putAll(recorded.pushesPuttingBack);
    stackSwitches.putAll(recorded.stackSwitches);
    dataConsumedBy.putAll(recorded.dataConsumedBy);
    dataOnTopAt.putAll(recorded.dataOnTopAt);
    poppedCallSites.putAll(recorded.poppedCallSites);
    returnsConsumedBy.putAll(recorded.returnsConsumedBy);
    pushedValues.putAll(recorded.pushedValues);
    calledThrough.putAll(recorded.calledThrough);
    abandoningRets.putAll(recorded.abandoningRets);
    returnSlots.putAll(recorded.returnSlots);
    layoutCallSites.addAll(recorded.layoutCallSites);
    callsLeftWithoutFrame.addAll(recorded.callsLeftWithoutFrame);
    lowestObservedStackSlot = Math.min(lowestObservedStackSlot, recorded.lowestObservedStackSlot);
  }

  public void learnFromForks(StackAnalyzer forked, Set<Integer> recordedSites) {
    forked.dynamicInvocation.keySet().removeAll(recordedSites);
    forked.dataConsumedBy.keySet().removeAll(recordedSites);
    learnFrom(forked);
  }

  public Set<Integer> getInvocationsSet(int pcValue1) {
    return new HashSet<>(dynamicInvocation.get(pcValue1));
  }

  public boolean listenEvents(StackListener stackListener) {
    return lastEvent != null && lastEvent.apply(stackListener);
  }

  public void addExecutionListener(InstructionExecutor instructionExecutor) {
    instructionExecutor.setExecutionListener(new ExecutionListener() {
      public void beforeExecution(Instruction instruction) {
        StackAnalyzer.this.beforeExecution(instruction);
      }

      public void afterExecution(Instruction instruction) {
        instruction.accept(after);
      }
    });
  }

  public void addEventListener(StackListener stackListener) {
    this.stackListener = stackListener;
  }
}
