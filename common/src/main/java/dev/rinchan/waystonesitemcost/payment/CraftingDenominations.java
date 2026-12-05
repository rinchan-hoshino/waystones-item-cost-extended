package dev.rinchan.waystonesitemcost.payment;

import java.lang.ref.ReferenceQueue;
import java.lang.ref.WeakReference;
import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Currency values derived from reversible, single-ingredient crafting recipes. */
public final class CraftingDenominations {
    private static final ReferenceQueue<List<Recipe>> QUEUE = new ReferenceQueue<>();
    private static final ConcurrentHashMap<IdentityWeakKey, GraphCache> CACHE = new ConcurrentHashMap<>();
    private static volatile GraphCache lastGraph;

    private CraftingDenominations() {
    }

    public record Recipe(String ingredient, int inputCount, String result, int outputCount) {
        public Recipe {
            if (ingredient == null || result == null || inputCount <= 0 || outputCount <= 0) {
                throw new IllegalArgumentException("A recipe requires item IDs and positive counts");
            }
        }

        private Recipe normalized() {
            int divisor = inputCount;
            int remainder = outputCount;
            while (remainder != 0) {
                int next = divisor % remainder;
                divisor = remainder;
                remainder = next;
            }
            return new Recipe(ingredient, inputCount / divisor, result, outputCount / divisor);
        }
    }

    /** Returns no conversion when recipes disagree about value or exceed the planner's range. */
    public static Optional<Map<String, Integer>> resolve(String currency, List<Recipe> recipes) {
        Objects.requireNonNull(currency, "currency");
        Objects.requireNonNull(recipes, "recipes");
        if (recipes.isEmpty()) {
            return Optional.of(Map.of(currency, 1));
        }
        GraphCache graph = lastGraph;
        if (graph == null || !graph.matches(recipes)) {
            graph = getOrBuildGraph(recipes);
            lastGraph = graph;
        }
        return graph.resolve(currency);
    }

    /** Package-private uncached implementation used to verify equivalence in tests. */
    static Optional<Map<String, Integer>> resolveUncached(String currency, List<Recipe> recipes) {
        Objects.requireNonNull(currency, "currency");
        Objects.requireNonNull(recipes, "recipes");
        return resolveFromEdges(currency, buildEdges(recipes));
    }

    private static GraphCache getOrBuildGraph(List<Recipe> recipes) {
        expungeStaleEntries();
        var lookup = new IdentityWeakKey(recipes, null);
        GraphCache existing = CACHE.get(lookup);
        if (existing != null) {
            return existing;
        }
        GraphCache built = new GraphCache(recipes, buildEdges(recipes));
        GraphCache raced = CACHE.putIfAbsent(new IdentityWeakKey(recipes, QUEUE), built);
        return raced != null ? raced : built;
    }

    private static void expungeStaleEntries() {
        IdentityWeakKey stale;
        while ((stale = (IdentityWeakKey) QUEUE.poll()) != null) {
            CACHE.remove(stale);
        }
    }

    private static Map<String, List<Recipe>> buildEdges(List<Recipe> recipes) {
        var ratios = new HashSet<Recipe>(Math.max(16, recipes.size()));
        for (var recipe : recipes) {
            ratios.add(recipe.normalized());
        }
        var edges = new HashMap<String, List<Recipe>>();
        for (var recipe : recipes) {
            if (recipe.ingredient().equals(recipe.result()) || recipe.inputCount() == recipe.outputCount()) {
                continue;
            }
            var ratio = recipe.normalized();
            boolean reversible = ratios.contains(new Recipe(ratio.result(), ratio.outputCount(),
                ratio.ingredient(), ratio.inputCount()));
            if (reversible) {
                edges.computeIfAbsent(recipe.ingredient(), ignored -> new ArrayList<>()).add(recipe);
            }
        }
        return edges;
    }

    private static Optional<Map<String, Integer>> resolveFromEdges(String currency, Map<String, List<Recipe>> edges) {
        var firstEdges = edges.get(currency);
        if (firstEdges == null || firstEdges.isEmpty()) {
            return Optional.of(Map.of(currency, 1));
        }
        var values = new LinkedHashMap<String, Fraction>();
        var pending = new ArrayDeque<String>();
        values.put(currency, new Fraction(BigInteger.ONE, BigInteger.ONE));
        pending.add(currency);
        while (!pending.isEmpty()) {
            var item = pending.remove();
            for (var edge : edges.getOrDefault(item, List.of())) {
                var value = values.get(item).multiply(edge.inputCount(), edge.outputCount());
                var previous = values.putIfAbsent(edge.result(), value);
                if (previous == null) {
                    pending.add(edge.result());
                } else if (!previous.equals(value)) {
                    return Optional.empty();
                }
            }
        }

        var scale = BigInteger.ONE;
        for (var value : values.values()) {
            scale = scale.divide(scale.gcd(value.denominator())).multiply(value.denominator());
        }
        var units = new LinkedHashMap<String, Integer>();
        try {
            for (var entry : values.entrySet()) {
                var value = entry.getValue();
                units.put(entry.getKey(), value.numerator().multiply(scale.divide(value.denominator())).intValueExact());
            }
        } catch (ArithmeticException overflow) {
            return Optional.empty();
        }
        // A smallest denomination must represent one unit so every overpayment can be returned exactly.
        return units.containsValue(1) ? Optional.of(Map.copyOf(units)) : Optional.empty();
    }

    private static final class GraphCache {
        private final WeakReference<List<Recipe>> sourceRef;
        private final Map<String, List<Recipe>> edges;
        private final ConcurrentHashMap<String, Optional<Map<String, Integer>>> resolved = new ConcurrentHashMap<>();

        private GraphCache(List<Recipe> source, Map<String, List<Recipe>> edges) {
            this.sourceRef = new WeakReference<>(source);
            this.edges = edges;
        }

        private boolean matches(List<Recipe> recipes) {
            return sourceRef.get() == recipes;
        }

        private Optional<Map<String, Integer>> resolve(String currency) {
            Optional<Map<String, Integer>> cached = resolved.get(currency);
            if (cached != null) {
                return cached;
            }
            return resolved.computeIfAbsent(currency, key -> resolveFromEdges(key, edges));
        }
    }

    private static final class IdentityWeakKey extends WeakReference<List<Recipe>> {
        private final int hash;

        private IdentityWeakKey(List<Recipe> referent, ReferenceQueue<List<Recipe>> queue) {
            super(referent, queue);
            this.hash = System.identityHashCode(referent);
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) return true;
            if (!(obj instanceof IdentityWeakKey other)) return false;
            List<Recipe> mine = get();
            return mine != null && mine == other.get();
        }
    }

    private record Fraction(BigInteger numerator, BigInteger denominator) {
        private Fraction {
            var divisor = numerator.gcd(denominator);
            numerator = numerator.divide(divisor);
            denominator = denominator.divide(divisor);
        }

        private Fraction multiply(int numerator, int denominator) {
            return new Fraction(this.numerator.multiply(BigInteger.valueOf(numerator)),
                this.denominator.multiply(BigInteger.valueOf(denominator)));
        }
    }
}
