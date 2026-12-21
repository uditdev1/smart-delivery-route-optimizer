package com.logismart.service;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * The route network as an adjacency map: node name -> (neighbour name -> km).
 * Nodes are the 4 hubs and the 8 zones. A HashMap gives O(1) distance lookup.
 */
public final class DistanceNetwork {
    private final Map<String, Map<String, Double>> km = new HashMap<String, Map<String, Double>>();
    private final Set<String> nodes = new LinkedHashSet<String>();

    public void put(String from, String to, double distance) {
        Map<String, Double> row = km.get(from);
        if (row == null) {
            row = new HashMap<String, Double>();
            km.put(from, row);
        }
        row.put(to, distance);
        nodes.add(from);
        nodes.add(to);
    }

    public boolean has(String node) {
        return nodes.contains(node);
    }

    public boolean hasDistance(String from, String to) {
        Map<String, Double> row = km.get(from);
        return row != null && row.containsKey(to);
    }

    /** Distance in km. Throws DataException if the pair is missing. */
    public double get(String from, String to) {
        Map<String, Double> row = km.get(from);
        Double d = row == null ? null : row.get(to);
        if (d == null) {
            throw new DataException("No distance found between " + from + " and " + to);
        }
        return d;
    }

    public Set<String> nodes() {
        return nodes;
    }
}
