package com.fpetrola.z80.bytecode.generators;

import com.fpetrola.z80.instructions.impl.Call;
import com.fpetrola.z80.instructions.impl.Ret;
import com.fpetrola.z80.routines.Routine;
import com.fpetrola.z80.routines.RoutineManager;
import com.fpetrola.z80.routines.RoutineManager.Outlined.Continuation;
import com.fpetrola.z80.transformations.StackAnalyzer;
import org.apache.commons.collections4.MultiValuedMap;

import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** The flow graph of a routine, with its parts as nodes: the parts to take out of it as called methods, its straight runs or by dominators, and the routine as a part. */
public class ControlFlowStructuring {
  private final Map<Integer, Set<Integer>> successors = new HashMap<>();
  private final Set<Integer> nodes = new LinkedHashSet<>(), leaving = new HashSet<>(), entries = new HashSet<>();
  private final Map<Integer, Routine> parts = new TreeMap<>();
  private final List<Integer> roots = new ArrayList<>();
  /** Where each node goes on outside the routine, and where the calls in it come back to when a return unwinds to this routine. */
  private final Map<Integer, Set<Integer>> outside = new HashMap<>();
  /** Where each node that goes on at one place, not through a register, goes, an unwinding aside. */
  private final Map<Integer, Integer> onlyNext = new HashMap<>();
  private final MultiValuedMap<Integer, Integer> catchPoints;
  private final RoutineManager routineManager;
  private final int entry;

  /** The nodes go on where {@link RoutineManager#goesOnAt} says, and at the catch points of their calls; the parts of the routine are nodes of their own that go on where the part does, and the siblings of a part are nodes where it ends (the head runs the loop among them); a node that calls, or goes on outside the routine at, an address where {@code unwindsAt} (an unwinding can come back from there) also goes on at the {@code landings}, where it comes back into the routine. The {@code entries} and where a jump through a register or a RET goes are roots: no part is entered there. */
  public ControlFlowStructuring(Routine routine, RoutineManager routineManager, Collection<Integer> entries, StackAnalyzer stackAnalyzer, Collection<Integer> landings, Predicate<Integer> unwindsAt) {
    this.routineManager = routineManager;
    entry = routine.getEntryPoint();
    catchPoints = routineManager.catchPointsOfCallsIn(routine);
    RoutineManager.Outlined mine = routineManager.outlined.get(routine);
    routineManager.outlined.forEach((piece, part) -> {
      if (piece != routine && (part.parent() == routine || mine != null && part.parent() == mine.parent()))
        parts.put(piece.getEntryPoint(), piece);
    });
    for (int address = routine.getStartAddress(); address <= routine.getEndAddress(); address++)
      if (routine.contains(address) && routineManager.getInstructionAt(address) != null)
        nodes.add(address);
    nodes.addAll(parts.keySet());
    for (int node : nodes) {
      Set<Integer> next = new LinkedHashSet<>();
      RoutineManager.Outlined part = parts.containsKey(node) ? routineManager.outlined.get(parts.get(node)) : null;
      boolean unwinds;
      if (part != null) {
        boolean own = mine == null;
        if (own)
          part.exits().forEach(exit -> next.add(exit.to()));
        if (part.leaves())
          leaving.add(node);
        unwinds = own && unwindsAt.test(node);
      } else {
        next.addAll(routineManager.goesOnAt(node, routine, stackAnalyzer, false));
        next.addAll(catchPoints.get(node));
        unwinds = routineManager.getInstructionAt(node) instanceof Call call ? unwindsAt.test(call.getJumpAddress()) : next.stream().anyMatch(to -> !nodes.contains(nodeOf(to)) && unwindsAt.test(to));
      }
      if (next.size() == 1 && (next.contains(routineManager.continuation(node, stackAnalyzer)) || next.contains(RoutineManager.fixedJumpTarget(routineManager.getInstructionAt(node)))))
        onlyNext.put(node, next.iterator().next());
      if (unwinds)
        next.addAll(landings);
      next.stream().filter(to -> !nodes.contains(to)).forEach(to -> outside.computeIfAbsent(node, k -> new LinkedHashSet<>()).add(to));
      successors.put(node, next.stream().map(this::nodeOf).filter(nodes::contains).collect(Collectors.toCollection(LinkedHashSet::new)));
    }
    roots.add(routine.getEntryPoint());
    this.entries.addAll(entries);
    Stream.concat(entries.stream(), stackAnalyzer.dynamicInvocation.values().stream()).filter(nodes::contains).filter(at -> at != routine.getEntryPoint()).distinct().sorted().forEach(roots::add);
  }

  /** A part of the routine to take out as a called method: entered only at {@code entry}, it goes on at one of {@code exits} outside it, in the routine or not (its method says which when there is more than one outcome), and {@code leaves} says whether it can end the routine instead with a RET. */
  public record Outline(int entry, Set<Integer> nodes, List<Continuation> exits, boolean leaves) {}

  private static final int LEAST_PART_BYTES = 64, LEAST_RUN_BYTES = 3, MOST_RUN_BYTES = 400;

  /** The straight runs of the routine as parts of one exit, in pieces of at most {@link #MOST_RUN_BYTES}: instructions that only go on at the next one, which nothing else comes into; no root, RET, jump through a register, instruction that goes on outside the routine, or one that shares a byte with another or with where a jump goes. A jump that ends a run does not count for {@link #LEAST_RUN_BYTES}, so no part only forwards, and a run that goes back to its own start stays. A call that may unwind stays in its run: the routine handles the unwinding after the part's call, as after any call. */
  public List<Outline> straightRuns() {
    Map<Integer, Long> comingIn = successors.values().stream().flatMap(Set::stream).collect(Collectors.groupingBy(node -> node, Collectors.counting()));
    Set<Integer> overlapped = sharingBytes(Stream.concat(nodes.stream(), outside.values().stream().flatMap(Set::stream)).collect(Collectors.toSet())).keySet();
    Predicate<Integer> straight = node -> onlyNext.containsKey(node) && !parts.containsKey(node) && !roots.contains(node) && !overlapped.contains(node) && !outside.containsKey(node) && !exitsOf(node, Set.of(node)).leaves();
    Map<Integer, Integer> following = new HashMap<>();
    nodes.stream().filter(straight).filter(node -> straight.test(onlyNext.get(node)) && comingIn.get(onlyNext.get(node)) == 1).forEach(node -> following.put(node, onlyNext.get(node)));
    List<Outline> runs = new ArrayList<>();
    Set<Integer> inner = new HashSet<>(following.values());
    nodes.stream().filter(straight).filter(node -> !inner.contains(node)).forEach(first -> {
      Set<Integer> chain = new LinkedHashSet<>();
      for (Integer node = first; node != null && chain.add(node); node = following.get(node)) ;
      List<Integer> run = new ArrayList<>(chain);
      for (int start = 0, end; start < run.size(); start = end) {
        int bytes = bytesOf(run.get(start));
        for (end = start + 1; end < run.size() && bytes + bytesOf(run.get(end)) <= MOST_RUN_BYTES; end++)
          bytes += bytesOf(run.get(end));
        int last = run.get(end - 1), exit = onlyNext.get(last);
        if (bytes - (RoutineManager.fixedJumpTarget(routineManager.getInstructionAt(last)) == exit ? bytesOf(last) : 0) >= LEAST_RUN_BYTES && exit != run.get(start))
          runs.add(new Outline(run.get(start), new LinkedHashSet<>(run.subList(start, end)), List.of(new Continuation(exit, last)), false));
      }
    });
    return runs;
  }

  /** For a routine the JVM rejected, parts to take out as called methods until at most {@code keep} bytes of the routine remain: each time the biggest region of at most {@code keep} bytes that one address dominates, one with a single outcome before any with several, so it is entered only there and what remains is a sequence of calls; where a chosen part goes on counts as an entry of what remains. A sibling of the routine is in no region: a part that goes there leaves to it. */
  public List<Outline> outlines(int keep) {
    List<Outline> chosen = new ArrayList<>();
    Set<Integer> remaining = nodes.stream().filter(node -> !parts.containsKey(node) || routineManager.outlined.get(parts.get(node)).parent().getEntryPoint() == entry).collect(Collectors.toCollection(LinkedHashSet::new));
    while (bytes(remaining) > keep) {
      List<Integer> dispatched = Stream.concat(roots.stream(), chosen.stream().flatMap(part -> part.exits().stream().map(Continuation::to))).distinct().filter(remaining::contains).toList();
      Map<Integer, Integer> idom = immediateDominators(remaining, dispatched);
      Map<Integer, List<Integer>> children = new HashMap<>();
      idom.forEach((node, dominator) -> children.computeIfAbsent(dominator, k -> new ArrayList<>()).add(node));
      Map<Integer, Integer> dominatedBytes = dominatedBytes(idom, children);
      Optional<Outline> best = remaining.stream().filter(entry -> !roots.contains(entry) && idom.containsKey(entry) && dominatedBytes.get(entry) <= keep && dominatedBytes.get(entry) >= LEAST_PART_BYTES)
          .map(entry -> outline(entry, dominated(entry, children))).flatMap(Optional::stream)
          .min(Comparator.comparing((Outline part) -> part.exits().size() + (part.leaves() ? 1 : 0) > 1).thenComparing(part -> -dominatedBytes.get(part.entry())));
      if (best.isEmpty())
        break;
      chosen.add(best.get());
      remaining.removeAll(best.get().nodes());
    }
    return chosen;
  }

  /**
   * The regions to make routines of their own: what each child of a root common to all the entries dominates (the code only an entry reaches, or where the
   * paths of two meet), when in the routine it only goes on at regions also taken, so it never comes back. The regions the {@code entries} lead to are taken
   * (not where only a jump through a register or a RET of the routine goes); none headed by the routine's entry or a {@code caught} address (today's stack
   * rule: its frame catches it), with parts, or sharing bytes with an instruction outside it.
   * Until the stack rule changes, {@code RoutineManager.splitAtEntriesFromOutside} cuts where this one may not: after popped and dropped returns.
   */
  public List<Outline> ownedByEntries(Set<Integer> caught) {
    Map<Integer, List<Integer>> children = new HashMap<>();
    immediateDominators(nodes, roots.stream().filter(nodes::contains).toList()).forEach((node, dominator) -> children.computeIfAbsent(dominator, k -> new ArrayList<>()).add(node));
    Map<Integer, Set<Integer>> shared = sharingBytes(nodes), regions = new HashMap<>(), next = new HashMap<>();
    for (int head : children.getOrDefault(-1, List.of())) {
      Set<Integer> region = dominated(head, children);
      if (head != entry && !caught.contains(head) && region.stream().allMatch(node -> !parts.containsKey(node) && region.containsAll(shared.getOrDefault(node, Set.of()))))
        regions.put(head, region);
      next.put(head, region.stream().flatMap(node -> successors.get(node).stream()).filter(to -> !region.contains(to)).collect(Collectors.toSet()));
    }
    Set<Integer> ending = new HashSet<>(), taken = new LinkedHashSet<>();
    for (boolean changed = true; changed; )
      changed = ending.addAll(regions.keySet().stream().filter(head -> ending.containsAll(next.get(head))).toList());
    ending.stream().filter(entries::contains).sorted().forEach(taken::add);
    for (boolean changed = true; changed; )
      changed = taken.addAll(taken.stream().flatMap(head -> next.get(head).stream()).toList());
    return taken.stream().map(head -> new Outline(head, regions.get(head), List.of(), false)).toList();
  }

  /** Each of these addresses with the instructions it shares a byte with: an instruction and an address inside it. */
  private Map<Integer, Set<Integer>> sharingBytes(Set<Integer> addresses) {
    Map<Integer, Set<Integer>> shared = new HashMap<>();
    nodes.forEach(node -> IntStream.range(node + 1, node + bytesOf(node)).filter(addresses::contains).forEach(inside -> {
      shared.computeIfAbsent(node, k -> new HashSet<>()).add(inside);
      shared.computeIfAbsent(inside, k -> new HashSet<>()).add(node);
    }));
    return shared;
  }

  private Optional<Outline> outline(int entry, Set<Integer> region) {
    return region.stream().anyMatch(node -> node != entry && roots.contains(node)) ? Optional.empty() : Optional.of(exitsOf(entry, region));
  }

  /** The whole routine as a part: where it goes on outside itself, and whether it can end with a RET. */
  public Outline whole() {
    return exitsOf(entry, nodes);
  }

  /** The node an address is at: itself, or the part it is inside. */
  private int nodeOf(int address) {
    return nodes.contains(address) ? address : parts.entrySet().stream().filter(part -> part.getValue().contains(address)).mapToInt(Map.Entry::getKey).findFirst().orElse(address);
  }

  private Outline exitsOf(int entry, Set<Integer> region) {
    List<Continuation> exits = new ArrayList<>();
    boolean leaves = false;
    for (int node : region) {
      Set<Integer> next = successors.getOrDefault(node, Set.of());
      leaves |= next.isEmpty() || leaving.contains(node) || !parts.containsKey(node) && routineManager.getInstructionAt(node) instanceof Ret;
      Stream.of(next, outside.getOrDefault(node, Set.of())).flatMap(Collection::stream).filter(to -> !region.contains(nodeOf(to))).map(to -> new Continuation(to, node)).filter(exit -> !exits.contains(exit)).forEach(exits::add);
    }
    return new Outline(entry, region, exits, leaves);
  }

  private int bytes(Set<Integer> addresses) {
    return addresses.stream().mapToInt(this::bytesOf).sum();
  }

  private int bytesOf(int node) {
    return parts.containsKey(node) ? 0 : routineManager.getInstructionAt(node).getLength();
  }

  /** The bytes each node's subtree of the dominator tree adds up to. */
  private Map<Integer, Integer> dominatedBytes(Map<Integer, Integer> idom, Map<Integer, List<Integer>> children) {
    Deque<Integer> pending = new ArrayDeque<>(children.getOrDefault(-1, List.of())), innerFirst = new ArrayDeque<>();
    while (!pending.isEmpty()) {
      int node = pending.pop();
      innerFirst.push(node);
      pending.addAll(children.getOrDefault(node, List.of()));
    }
    Map<Integer, Integer> total = new HashMap<>();
    for (int node : innerFirst)
      total.merge(idom.get(node), total.merge(node, bytesOf(node), Integer::sum), Integer::sum);
    return total;
  }

  /** The immediate dominator of each node reachable in the subgraph from these entries (Cooper, Harvey and Kennedy); the entries hang from a virtual root, -1. */
  private Map<Integer, Integer> immediateDominators(Set<Integer> subgraph, List<Integer> entries) {
    Map<Integer, Set<Integer>> predecessors = new HashMap<>();
    subgraph.forEach(node -> successors.getOrDefault(node, Set.of()).stream().filter(subgraph::contains).forEach(to -> predecessors.computeIfAbsent(to, k -> new HashSet<>()).add(node)));
    List<Integer> order = new ArrayList<>(preorder(subgraph, entries).entrySet().stream().sorted(Map.Entry.comparingByValue()).map(Map.Entry::getKey).toList());
    Map<Integer, Integer> position = new HashMap<>(), idom = new HashMap<>();
    for (int i = 0; i < order.size(); i++)
      position.put(order.get(i), i);
    position.put(-1, -1);
    entries.forEach(root -> idom.put(root, -1));
    for (boolean changed = true; changed; ) {
      changed = false;
      for (int node : order) {
        if (entries.contains(node))
          continue;
        int dominator = -2;
        for (int from : predecessors.getOrDefault(node, Set.of()))
          if (idom.containsKey(from)) {
            int a = from, b = dominator == -2 ? from : dominator;
            while (a != b)
              if (position.get(a) > position.get(b))
                a = idom.get(a);
              else
                b = idom.get(b);
            dominator = a;
          }
        if (dominator != -2 && !Integer.valueOf(dominator).equals(idom.put(node, dominator)))
          changed = true;
      }
    }
    return idom;
  }

  /** The nodes the entry dominates: its subtree in the dominator tree. */
  private static Set<Integer> dominated(int entry, Map<Integer, List<Integer>> children) {
    Set<Integer> subtree = new LinkedHashSet<>();
    Deque<Integer> pending = new ArrayDeque<>(List.of(entry));
    while (!pending.isEmpty()) {
      int node = pending.pop();
      if (subtree.add(node))
        pending.addAll(children.getOrDefault(node, List.of()));
    }
    return subtree;
  }

  private Map<Integer, Integer> preorder(Set<Integer> nodes, List<Integer> roots) {
    Map<Integer, Integer> order = new HashMap<>();
    Deque<Integer> pending = new ArrayDeque<>();
    for (int root : roots) {
      pending.push(root);
      while (!pending.isEmpty()) {
        int node = pending.pop();
        if (!nodes.contains(node) || order.containsKey(node))
          continue;
        order.put(node, order.size());
        List<Integer> next = new ArrayList<>(successors.getOrDefault(node, Set.of()));
        Collections.reverse(next);
        next.forEach(pending::push);
      }
    }
    nodes.stream().filter(n -> !order.containsKey(n)).forEach(n -> order.put(n, order.size()));
    return order;
  }
}
