package io.github.maershal.spanigation.domain.learning

/**
 * Cheapest flow sent one unit at a time. A later unit may reroute earlier ones, so no early choice can spoil
 * the total. Among equally cheap paths the one found first wins, which makes the order of adding edges matter.
 */
internal class MinCostFlow(nodes: Int) {
    class Edge(val from: Int, val to: Int, internal var left: Int, val cost: Int) {
        internal lateinit var reverse: Edge

        /** Units sent through this edge. */
        val flow: Int get() = reverse.left
    }

    private val edges = List(nodes) { mutableListOf<Edge>() }

    /** [cost] must not be negative. */
    fun addEdge(from: Int, to: Int, capacity: Int, cost: Int): Edge {
        val edge = Edge(from, to, capacity, cost)
        edge.reverse = Edge(to, from, 0, -cost).also { it.reverse = edge }
        edges[from] += edge
        edges[to] += edge.reverse
        return edge
    }

    /** Sends one more unit along the cheapest path, or returns false when there is no path left. */
    fun sendOne(source: Int, sink: Int): Boolean {
        val cost = IntArray(edges.size) { Int.MAX_VALUE }
        val cameBy = arrayOfNulls<Edge>(edges.size)
        val queue = ArrayDeque(listOf(source))
        val isQueued = BooleanArray(edges.size)
        cost[source] = 0
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            isQueued[node] = false
            for (edge in edges[node]) {
                if (edge.left == 0 || cost[node] + edge.cost >= cost[edge.to]) continue
                cost[edge.to] = cost[node] + edge.cost
                cameBy[edge.to] = edge
                if (!isQueued[edge.to]) {
                    isQueued[edge.to] = true
                    queue += edge.to
                }
            }
        }
        if (cameBy[sink] == null) return false
        var node = sink
        while (node != source) {
            val edge = checkNotNull(cameBy[node])
            edge.left--
            edge.reverse.left++
            node = edge.from
        }
        return true
    }
}
