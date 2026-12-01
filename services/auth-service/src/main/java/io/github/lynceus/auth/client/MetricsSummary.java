package io.github.lynceus.auth.client;

public class MetricsSummary {
    private long totalIngestions;
    private long distinctRepos;
    private int releaseGroups;
    private boolean healthy;

    public MetricsSummary() {}

    public long getTotalIngestions() { return totalIngestions; }
    public void setTotalIngestions(long totalIngestions) { this.totalIngestions = totalIngestions; }
    public long getDistinctRepos() { return distinctRepos; }
    public void setDistinctRepos(long distinctRepos) { this.distinctRepos = distinctRepos; }
    public int getReleaseGroups() { return releaseGroups; }
    public void setReleaseGroups(int releaseGroups) { this.releaseGroups = releaseGroups; }
    public boolean isHealthy() { return healthy; }
    public void setHealthy(boolean healthy) { this.healthy = healthy; }
}
