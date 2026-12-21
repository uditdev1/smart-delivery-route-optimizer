package com.logismart.service;

/** One line of the baseline-vs-optimized comparison table. */
public final class KpiRow {
    public final String kpi;
    public final String unit;
    public final double baseline;
    public final double optimized;
    public final String change;          // e.g. "-45.2%" or "+12.3 pts"
    public final boolean lowerIsBetter;
    public final boolean improved;

    public KpiRow(String kpi, String unit, double baseline, double optimized, boolean lowerIsBetter,
                  boolean isRate) {
        this.kpi = kpi;
        this.unit = unit;
        this.baseline = baseline;
        this.optimized = optimized;
        this.lowerIsBetter = lowerIsBetter;
        double diff = optimized - baseline;
        if (isRate) {
            this.change = String.format("%+.1f pts", diff);
        } else if (baseline == 0) {
            this.change = "n/a";
        } else {
            this.change = String.format("%+.1f%%", diff / baseline * 100.0);
        }
        this.improved = lowerIsBetter ? diff < 0 : diff > 0;
    }
}
