package com.fpetrola.z80.bytecode;

import org.jgrapht.Graph;
import org.jgrapht.Graphs;
import org.jgrapht.alg.connectivity.KosarajuStrongConnectivityInspector;
import org.jgrapht.graph.AsSubgraph;
import org.jgrapht.graph.DefaultDirectedGraph;
import org.jgrapht.graph.DefaultEdge;
import org.jgrapht.traverse.BreadthFirstIterator;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodTooLargeException;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.BasicInterpreter;
import org.objectweb.asm.tree.analysis.BasicVerifier;

import java.util.*;
import java.util.stream.Collectors;

import static org.objectweb.asm.Opcodes.*;

/**
 * The same program with every loop entered at one place, as a decompiler needs it. A loop entered at several keeps one as its head. From another entry, what
 * runs before the head is repeated outside the loop when it is short; if not, it goes through the head with its number in a local variable that only the head
 * looks at, and puts back to 0.
 */
public class SingleEntryLoops {
  /** In instructions of the JVM: what an entry repeats at most; past it, it goes through the variable. */
  private static final int MOST_REPEATED_INSTRUCTIONS = 60;
  private final String type;
  private final MethodNode method;
  private Graph<AbstractInsnNode, DefaultEdge> flow;

  private SingleEntryLoops(String type, MethodNode method) {
    this.type = type;
    this.method = method;
  }

  /** Without stack frames: for the decompiler, not for the JVM. A method that cannot be rewritten stays as it is. */
  public static byte[] of(byte[] bytecode) {
    ClassReader reader = new ClassReader(bytecode);
    ClassNode type = new ClassNode();
    reader.accept(type, ClassReader.SKIP_FRAMES);
    type.methods.replaceAll(method -> {
      MethodNode copy = new MethodNode(method.access, method.name, method.desc, method.signature, method.exceptions.toArray(String[]::new));
      method.accept(copy);
      try {
        return method.instructions.size() > 0 && new SingleEntryLoops(type.name, copy).rewrite(new ClassWriter(reader, ClassWriter.COMPUTE_MAXS)) ? copy : method;
      } catch (AnalyzerException | MethodTooLargeException e) {
        System.out.println("LOOPS NOT REDUCED " + method.name + method.desc + ": " + e.getMessage());
        return method;
      }
    });
    ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
    type.accept(writer);
    return writer.toByteArray();
  }

  private boolean rewrite(ClassWriter measured) throws AnalyzerException {
    int locals = method.maxLocals;
    method.maxStack++;
    method.instructions.insert(new LabelNode());
    flow = flow();
    Graph<AbstractInsnNode, DefaultEdge> original = flow;
    enterOnce(flow.vertexSet());
    if (flow == original)
      return false;
    try {
      new Analyzer<>(new BasicVerifier()).analyze(type, method);
    } catch (AnalyzerException unassigned) {
      assignAtTheStart(locals);
      new Analyzer<>(new BasicVerifier()).analyze(type, method);
    }
    measured.visit(V1_8, 0, type, null, "java/lang/Object", null);
    method.accept(measured);
    measured.toByteArray();
    return true;
  }

  /** The way to an entry can assign a local that the way through the head does not. */
  private void assignAtTheStart(int locals) {
    for (int local = (Type.getArgumentsAndReturnSizes(method.desc) >> 2) - ((method.access & ACC_STATIC) != 0 ? 1 : 0); local < locals; local++) {
      int variable = local;
      Set<Integer> uses = Arrays.stream(method.instructions.toArray()).filter(instruction -> instruction instanceof VarInsnNode use && use.var == variable).map(AbstractInsnNode::getOpcode).collect(Collectors.toSet());
      if (Set.of(ILOAD, ISTORE).containsAll(uses))
        method.instructions.insert(set(local, 0));
      else if (Set.of(ALOAD, ASTORE).containsAll(uses)) {
        method.instructions.insert(new VarInsnNode(ASTORE, local));
        method.instructions.insert(new InsnNode(ACONST_NULL));
      }
    }
  }

  private void enterOnce(Set<AbstractInsnNode> nodes) throws AnalyzerException {
    boolean copying = method.tryCatchBlocks.isEmpty();
    List<Set<AbstractInsnNode>> loops = new KosarajuStrongConnectivityInspector<>(new AsSubgraph<>(flow, nodes)).stronglyConnectedSets().stream().filter(members -> members.size() > 1)
        .map(members -> nodes.stream().filter(members::contains).collect(Collectors.<AbstractInsnNode, Set<AbstractInsnNode>>toCollection(LinkedHashSet::new)))
        .sorted(Comparator.comparingInt(loop -> method.instructions.indexOf(loop.iterator().next()))).toList();
    for (Set<AbstractInsnNode> loop : loops) {
      List<LabelNode> entries = loop.stream().filter(node -> !comingFromOutside(node, loop).isEmpty()).map(LabelNode.class::cast).toList();
      LabelNode head = entries.stream().min(Comparator.comparingLong(entry -> length(lapBefore(entry, entries, loop)))).orElseThrow();
      List<LabelNode> others = new ArrayList<>(), copied = new ArrayList<>();
      for (LabelNode entry : entries)
        if (entry != head) {
          (copying && length(lapBefore(head, List.of(entry), loop)) <= MOST_REPEATED_INSTRUCTIONS ? copied : others).add(entry);
        }
      if (!copied.isEmpty())
        enterOnce(repeatBefore(head, copied, loop));
      if (!others.isEmpty())
        enterThrough(head, others, loop);
      loop.remove(head);
      enterOnce(loop);
    }
  }

  private List<AbstractInsnNode> comingFromOutside(AbstractInsnNode node, Set<AbstractInsnNode> loop) {
    return Graphs.predecessorListOf(flow, node).stream().filter(from -> !loop.contains(from)).toList();
  }

  /** What runs of the loop from these entries, the head aside, before it comes to the head. */
  private Set<AbstractInsnNode> lapBefore(LabelNode head, List<LabelNode> entries, Set<AbstractInsnNode> loop) {
    Set<AbstractInsnNode> rest = new HashSet<>(loop), lap = new HashSet<>();
    rest.remove(head);
    new BreadthFirstIterator<>(new AsSubgraph<>(flow, rest), List.<AbstractInsnNode>copyOf(entries.stream().filter(entry -> entry != head).toList())).forEachRemaining(lap::add);
    return lap;
  }

  /** In instructions of the JVM. */
  private static long length(Set<AbstractInsnNode> code) {
    return code.stream().filter(instruction -> instruction.getOpcode() >= 0).count();
  }

  private Set<AbstractInsnNode> repeatBefore(LabelNode head, List<LabelNode> entries, Set<AbstractInsnNode> loop) throws AnalyzerException {
    Set<AbstractInsnNode> lap = lapBefore(head, entries, loop), repeated = new LinkedHashSet<>();
    Map<LabelNode, LabelNode> labels = new HashMap<>();
    for (AbstractInsnNode instruction : method.instructions)
      if (instruction instanceof LabelNode label)
        labels.put(label, lap.contains(label) ? new LabelNode() : label);
    loop.stream().filter(lap::contains).forEach(instruction -> {
      repeated.add(instruction.clone(labels));
      AbstractInsnNode next = instruction.getNext();
      if (next != null && flow.containsEdge(instruction, next) && !lap.contains(next)) {
        LabelNode after = next instanceof LabelNode label ? label : new LabelNode();
        if (after != next)
          method.instructions.insert(instruction, after);
        repeated.add(new JumpInsnNode(GOTO, after));
      }
    });
    entries.forEach(entry -> comingFromOutside(entry, loop).forEach(from -> redirect(from, entry, labels.get(entry))));
    repeated.forEach(method.instructions::add);
    flow = flow();
    return repeated;
  }

  private void enterThrough(LabelNode head, List<LabelNode> others, Set<AbstractInsnNode> loop) throws AnalyzerException {
    if (method.tryCatchBlocks.stream().anyMatch(block -> block.handler == head || others.contains(block.handler)))
      throw new AnalyzerException(head, "a loop entered at several places, one an exception handler");
    int entered = method.maxLocals++;
    named(method, "entry", "I", entered);
    LabelNode body = new LabelNode();
    LabelNode[] cases = others.stream().map(entry -> new LabelNode()).toArray(LabelNode[]::new);
    InsnList dispatch = new InsnList();
    dispatch.add(new VarInsnNode(ILOAD, entered));
    dispatch.add(cases.length == 1 ? new JumpInsnNode(IFEQ, body) : new TableSwitchInsnNode(1, cases.length, body, cases));
    for (int i = 0; i < cases.length; i++) {
      LabelNode entry = others.get(i);
      for (AbstractInsnNode from : comingFromOutside(entry, loop)) {
        LabelNode arrival = new LabelNode();
        redirect(from, entry, arrival);
        method.instructions.add(arrival);
        method.instructions.add(set(entered, i + 1));
        method.instructions.add(new JumpInsnNode(GOTO, head));
      }
      dispatch.add(cases[i]);
      dispatch.add(set(entered, 0));
      dispatch.add(new JumpInsnNode(GOTO, entry));
    }
    dispatch.add(body);
    method.instructions.insert(head, dispatch);
    method.instructions.insert(set(entered, 0));
    flow = flow();
  }

  private static InsnList set(int variable, int value) {
    InsnList code = new InsnList();
    code.add(new IntInsnNode(SIPUSH, value));
    code.add(new VarInsnNode(ISTORE, variable));
    return code;
  }

  private void redirect(AbstractInsnNode from, LabelNode to, LabelNode instead) {
    if (from.getNext() == to)
      method.instructions.insert(from, new JumpInsnNode(GOTO, instead));
    retarget(from, label -> label == to ? instead : label);
  }

  /** Gives the local a name the decompiler shows, over the whole method: the first {@code name}, then {@code name2}, ... */
  static void named(MethodNode method, String name, String descriptor, int local) {
    if (method.localVariables == null)
      method.localVariables = new ArrayList<>();
    long same = method.localVariables.stream().filter(variable -> variable.name.startsWith(name)).count();
    LabelNode start = new LabelNode(), end = new LabelNode();
    method.instructions.insert(start);
    method.instructions.add(end);
    method.localVariables.add(new LocalVariableNode(same == 0 ? name : name + (same + 1), descriptor, null, start, end, local));
  }

  /** Where a jump or a switch goes, mapped. */
  static void retarget(AbstractInsnNode instruction, java.util.function.UnaryOperator<LabelNode> to) {
    switch (instruction) {
      case JumpInsnNode jump -> jump.label = to.apply(jump.label);
      case TableSwitchInsnNode table -> {
        table.labels.replaceAll(to);
        table.dflt = to.apply(table.dflt);
      }
      case LookupSwitchInsnNode lookup -> {
        lookup.labels.replaceAll(to);
        lookup.dflt = to.apply(lookup.dflt);
      }
      default -> {}
    }
  }

  private Graph<AbstractInsnNode, DefaultEdge> flow() throws AnalyzerException {
    Graph<AbstractInsnNode, DefaultEdge> graph = new DefaultDirectedGraph<>(DefaultEdge.class);
    method.instructions.forEach(graph::addVertex);
    new Analyzer<>(new BasicInterpreter()) {
      protected void newControlFlowEdge(int from, int to) {
        graph.addEdge(method.instructions.get(from), method.instructions.get(to));
      }

      protected boolean newControlFlowExceptionEdge(int from, int handler) {
        newControlFlowEdge(from, handler);
        return true;
      }
    }.analyze(type, method);
    return graph;
  }
}
