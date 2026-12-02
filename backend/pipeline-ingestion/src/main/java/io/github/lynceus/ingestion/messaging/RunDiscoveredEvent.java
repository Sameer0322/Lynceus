package io.github.lynceus.ingestion.messaging;

/** Emitted after each successful /pipeline-summary fetch to notify build-metrics of active repos. */
public class RunDiscoveredEvent {

    private String repo;
    private String fetchedAt;
    private int workflowCount;

    public RunDiscoveredEvent() {}

    public RunDiscoveredEvent(String repo, String fetchedAt, int workflowCount) {
        this.repo = repo;
        this.fetchedAt = fetchedAt;
        this.workflowCount = workflowCount;
    }

    public String getRepo() { return repo; }
    public void setRepo(String repo) { this.repo = repo; }

    public String getFetchedAt() { return fetchedAt; }
    public void setFetchedAt(String fetchedAt) { this.fetchedAt = fetchedAt; }

    public int getWorkflowCount() { return workflowCount; }
    public void setWorkflowCount(int workflowCount) { this.workflowCount = workflowCount; }
}
