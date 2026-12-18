package com.fpetrola.z80.bytecode;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.*;

import java.util.*;

import static org.objectweb.asm.Opcodes.*;

/**
 * The same program with each giant method cut into private methods for a decompiler: each time the longest stretch entered only at its start, with the JVM
 * stack empty there and wherever it leaves to. A piece returns 0 to go on after it, 1 to return, or the number of another place to go; the locals it shares
 * with the method go in arrays the method passes it, since the method can run again inside itself.
 */
public class MethodPieces {
  private static final int MOST_EXITS = 32, FEWEST_INSTRUCTIONS = 50;
  private final ClassNode type;
  private final MethodNode method;
  private final List<MethodNode> pieces = new ArrayList<>();
  private final IntInsnNode[] sizes = new IntInsnNode[2];
  private final Map<Integer, String> referenceTypes;
  private LabelNode body;
  private int arrays;

  private MethodPieces(ClassNode type, MethodNode method) throws AnalyzerException {
    this.type = type;
    this.method = method;
    referenceTypes = referenceTypes();
  }

  public static byte[] of(byte[] bytecode) {
    return of(bytecode, 10000, 2000);
  }

  /** Methods of more than {@code most} instructions in pieces of at most {@code mostInPiece}; the same bytes when there are none. */
  public static byte[] of(byte[] bytecode, int most, int mostInPiece) {
    ClassNode type = new ClassNode();
    new ClassReader(bytecode).accept(type, ClassReader.SKIP_FRAMES);
    boolean cut = false;
    for (MethodNode original : List.copyOf(type.methods))
      if (instructions(original) > most)
        try {
          if (!original.tryCatchBlocks.isEmpty() || !original.desc.endsWith(")V") || original.name.startsWith("<"))
            throw new IllegalStateException("not a plain void method");
          MethodNode copy = new MethodNode(original.access, original.name, original.desc, original.signature, original.exceptions.toArray(String[]::new));
          original.accept(copy);
          copy.localVariables = null;
          for (AbstractInsnNode instruction : copy.instructions.toArray())
            if (instruction instanceof LineNumberNode)
              copy.instructions.remove(instruction);
          MethodPieces cutting = new MethodPieces(type, copy);
          while (instructions(copy) > mostInPiece && cutting.cutOut(mostInPiece)) ;
          for (MethodNode method : cutting.pieces)
            new Analyzer<>(new BasicVerifier()).analyze(type.name, method);
          new Analyzer<>(new BasicVerifier()).analyze(type.name, copy);
          type.methods.set(type.methods.indexOf(original), copy);
          type.methods.addAll(cutting.pieces);
          cut = true;
        } catch (AnalyzerException | RuntimeException e) {
          System.out.println("NOT IN PIECES " + original.name + original.desc + ": " + e);
        }
    if (!cut)
      return bytecode;
    ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
    type.accept(writer);
    return writer.toByteArray();
  }

  private static int instructions(MethodNode method) {
    return (int) Arrays.stream(method.instructions.toArray()).filter(instruction -> instruction.getOpcode() >= 0).count();
  }

  /** Takes out the longest stretch of at most {@code most} instructions; false when none is worth it. */
  private boolean cutOut(int most) throws AnalyzerException {
    AbstractInsnNode[] code = method.instructions.toArray();
    int n = code.length;
    int[] firstIn = new int[n], lastIn = new int[n], counted = new int[n + 1];
    Arrays.fill(firstIn, n);
    Arrays.fill(lastIn, -1);
    List<List<Integer>> next = new ArrayList<>();
    for (int i = 0; i < n; i++)
      next.add(new ArrayList<>());
    Frame<BasicValue>[] frames = new Analyzer<>(new BasicInterpreter()) {
      protected void newControlFlowEdge(int from, int to) {
        next.get(from).add(to);
      }
    }.analyze(type.name, method);
    boolean[] empty = new boolean[n];
    for (int i = 0; i < n; i++) {
      empty[i] = frames[i] != null && frames[i].getStackSize() == 0;
      counted[i + 1] = counted[i] + (code[i].getOpcode() >= 0 ? 1 : 0);
      int from = i;
      List<Integer> targets = new ArrayList<>(next.get(i));
      SingleEntryLoops.retarget(code[i], label -> {
        targets.add(method.instructions.indexOf(label));
        return label;
      });
      for (int to : targets)
        if (to != from + 1 || next.get(from).contains(to)) {
          firstIn[to] = Math.min(firstIn[to], from);
          lastIn[to] = Math.max(lastIn[to], from);
        }
    }
    int first = -1, end = -1;
    for (int start = body == null ? 1 : method.instructions.indexOf(body) + 1; start < n; start++) {
      if (!empty[start])
        continue;
      int comingIn = -1, unfit = -1;
      Set<Integer> back = new HashSet<>();
      TreeSet<Integer> forward = new TreeSet<>();
      for (int last = start; last < n; last++) {
        if (last != start) {
          comingIn = Math.max(comingIn, lastIn[last]);
          if (firstIn[last] < start)
            break;
        }
        for (int to : next.get(last))
          if (to < start || to > last) {
            (to < start ? back : forward).add(to);
            unfit = empty[to] ? unfit : Math.max(unfit, to);
          }
        int after = last + 1, size = counted[after] - counted[start];
        if (unfit >= 0 && unfit < start || size > most || back.size() > MOST_EXITS || code[last].getOpcode() == ATHROW)
          break;
        if (comingIn < after && after < n && empty[after] && unfit <= after && back.size() + forward.tailSet(after, false).size() <= MOST_EXITS && size > (first < 0 ? 0 : counted[end] - counted[first])) {
          first = start;
          end = after;
        }
      }
    }
    if (first < 0 || counted[end] - counted[first] < FEWEST_INSTRUCTIONS)
      return false;
    takeOut(code, first, end);
    return true;
  }

  private void takeOut(AbstractInsnNode[] code, int first, int end) {
    int self = (method.access & ACC_STATIC) != 0 ? 0 : 1, arrays = arrays();
    Set<Integer> inside = new HashSet<>(), outside = new HashSet<>();
    for (int parameter = self; parameter < firstLocal(); parameter++)
      outside.add(parameter);
    for (int i = 0; i < code.length; i++) {
      int local = code[i] instanceof VarInsnNode use ? use.var : code[i] instanceof IincInsnNode increment ? increment.var : -1;
      if (local >= self && local < arrays)
        (i >= first && i < end ? inside : outside).add(local);
    }
    inside.retainAll(outside);
    LabelNode after = labelAt(code[end]), call = labelAt(code[first]), start = new LabelNode(), goesOn = new LabelNode(), returning = new LabelNode();
    inside.forEach(this::intoArrays);
    MethodNode piece = new MethodNode(ACC_PRIVATE | method.access & ACC_STATIC, method.name + "_" + (pieces.size() + 1), "([I[Ljava/lang/Object;)I", null, null);
    piece.instructions.add(new VarInsnNode(ALOAD, self));
    piece.instructions.add(new VarInsnNode(ALOAD, self + 1));
    piece.instructions.add(new VarInsnNode(ASTORE, arrays + 1));
    piece.instructions.add(new VarInsnNode(ASTORE, arrays));
    piece.instructions.add(start);
    Set<AbstractInsnNode> moved = new HashSet<>();
    for (AbstractInsnNode instruction = call.getNext(), following; instruction != after; instruction = following) {
      following = instruction.getNext();
      method.instructions.remove(instruction);
      piece.instructions.add(instruction);
      moved.add(instruction);
    }
    Map<LabelNode, LabelNode> to = new HashMap<>(Map.of(after, goesOn, call, start));
    List<LabelNode> cases = new ArrayList<>(List.of(after, returning));
    InsnList leaving = new InsnList();
    for (AbstractInsnNode instruction : piece.instructions.toArray()) {
      SingleEntryLoops.retarget(instruction, label -> moved.contains(label) ? label : to.computeIfAbsent(label, elsewhere -> {
        LabelNode exit = new LabelNode();
        leaving.add(exit);
        leaving.add(new IntInsnNode(SIPUSH, cases.size()));
        leaving.add(new InsnNode(IRETURN));
        cases.add(elsewhere);
        return exit;
      }));
      if (instruction.getOpcode() == RETURN) {
        piece.instructions.insertBefore(instruction, new InsnNode(ICONST_1));
        piece.instructions.set(instruction, new InsnNode(IRETURN));
      }
    }
    piece.instructions.add(goesOn);
    piece.instructions.add(new InsnNode(ICONST_0));
    piece.instructions.add(new InsnNode(IRETURN));
    piece.instructions.add(leaving);
    piece.maxLocals = method.maxLocals;
    SingleEntryLoops.named(piece, "shared", "[I", arrays);
    SingleEntryLoops.named(piece, "sharedReferences", "[Ljava/lang/Object;", arrays + 1);
    piece.maxStack = method.maxStack += 3;
    InsnList invoke = new InsnList();
    if (self == 1)
      invoke.add(new VarInsnNode(ALOAD, 0));
    invoke.add(new VarInsnNode(ALOAD, arrays));
    invoke.add(new VarInsnNode(ALOAD, arrays + 1));
    invoke.add(new MethodInsnNode(self == 1 ? INVOKEVIRTUAL : INVOKESTATIC, type.name, piece.name, piece.desc));
    invoke.add(new TableSwitchInsnNode(0, cases.size() - 1, after, cases.toArray(LabelNode[]::new)));
    invoke.add(returning);
    invoke.add(new InsnNode(RETURN));
    method.instructions.insert(call, invoke);
    pieces.add(piece);
  }

  private LabelNode labelAt(AbstractInsnNode instruction) {
    if (instruction instanceof LabelNode label)
      return label;
    LabelNode label = new LabelNode();
    method.instructions.insertBefore(instruction, label);
    return label;
  }

  private int firstLocal() {
    return (Type.getArgumentsAndReturnSizes(method.desc) >> 2) - ((method.access & ACC_STATIC) != 0 ? 1 : 0);
  }

  /** The locals with the int[] and the Object[], created at the start of the method; {@link #body} follows. */
  private int arrays() {
    if (body == null) {
      InsnList create = new InsnList();
      create.add(sizes[0] = new IntInsnNode(SIPUSH, 0));
      create.add(new IntInsnNode(NEWARRAY, T_INT));
      create.add(new VarInsnNode(ASTORE, arrays = method.maxLocals));
      create.add(sizes[1] = new IntInsnNode(SIPUSH, 0));
      create.add(new TypeInsnNode(ANEWARRAY, "java/lang/Object"));
      create.add(new VarInsnNode(ASTORE, method.maxLocals + 1));
      create.add(body = new LabelNode());
      method.instructions.insert(create);
      method.maxLocals += 2;
      SingleEntryLoops.named(method, "shared", "[I", arrays);
      SingleEntryLoops.named(method, "sharedReferences", "[Ljava/lang/Object;", arrays + 1);
    }
    return arrays;
  }

  /** The local becomes a slot of one of the arrays; a parameter is copied there at the start. */
  private void intoArrays(int local) {
    boolean reference = false;
    for (AbstractInsnNode instruction : method.instructions)
      if (instruction instanceof VarInsnNode use && use.var == local) {
        if (use.getOpcode() != ILOAD && use.getOpcode() != ISTORE && use.getOpcode() != ALOAD && use.getOpcode() != ASTORE)
          throw new IllegalStateException("local " + local + " is not an int or a reference");
        reference |= use.getOpcode() == ALOAD || use.getOpcode() == ASTORE;
      }
    int kind = reference ? 1 : 0, slot = sizes[kind].operand++;
    for (AbstractInsnNode instruction : method.instructions.toArray())
      if (instruction instanceof VarInsnNode use && use.var == local)
        replace(instruction, use.getOpcode() == ILOAD || use.getOpcode() == ALOAD ? load(kind, slot, referenceTypes.get(local)) : store(kind, slot));
      else if (instruction instanceof IincInsnNode increment && increment.var == local) {
        InsnList add = load(kind, slot, null);
        add.add(new LdcInsnNode(increment.incr));
        add.add(new InsnNode(IADD));
        add.add(store(kind, slot));
        replace(instruction, add);
      }
    if (local < firstLocal()) {
      InsnList copy = new InsnList();
      copy.add(new VarInsnNode(reference ? ALOAD : ILOAD, local));
      copy.add(store(kind, slot));
      method.instructions.insertBefore(body, copy);
    }
  }

  private void replace(AbstractInsnNode instruction, InsnList with) {
    method.instructions.insert(instruction, with);
    method.instructions.remove(instruction);
  }

  private InsnList load(int kind, int slot, String cast) {
    InsnList load = new InsnList();
    load.add(new VarInsnNode(ALOAD, arrays() + kind));
    load.add(new IntInsnNode(SIPUSH, slot));
    load.add(new InsnNode(kind == 1 ? AALOAD : IALOAD));
    if (cast != null && !cast.equals("java/lang/Object"))
      load.add(new TypeInsnNode(CHECKCAST, cast));
    return load;
  }

  private InsnList store(int kind, int slot) {
    InsnList store = new InsnList();
    store.add(new VarInsnNode(ALOAD, arrays() + kind));
    store.add(new InsnNode(SWAP));
    store.add(new IntInsnNode(SIPUSH, slot));
    store.add(new InsnNode(SWAP));
    store.add(new InsnNode(kind == 1 ? AASTORE : IASTORE));
    return store;
  }

  /** The type of what the method stores in each reference local, before any piece. */
  private Map<Integer, String> referenceTypes() throws AnalyzerException {
    Map<Integer, String> types = new HashMap<>();
    Frame<BasicValue>[] frames = new Analyzer<>(new SimpleVerifier(ASM9, Type.getObjectType(type.name), Type.getObjectType(type.superName), null, false) {
      protected boolean isAssignableFrom(Type to, Type from) {
        try {
          return super.isAssignableFrom(to, from);
        } catch (RuntimeException unknown) {
          return to.getInternalName().equals("java/lang/Object");
        }
      }
    }).analyze(type.name, method);
    for (int i = 0; i < frames.length; i++)
      if (frames[i] != null && method.instructions.get(i) instanceof VarInsnNode store && store.getOpcode() == ASTORE) {
        Type stored = frames[i].getStack(frames[i].getStackSize() - 1).getType();
        types.merge(store.var, stored == null || stored.getSort() != Type.ARRAY && stored.getSort() != Type.OBJECT || stored.getInternalName().equals("null") ? "java/lang/Object" : stored.getInternalName(), (one, other) -> one.equals(other) ? one : "java/lang/Object");
      }
    return types;
  }
}
