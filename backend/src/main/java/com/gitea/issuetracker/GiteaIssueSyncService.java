package com.gitea.issuetracker;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

@Service
public class GiteaIssueSyncService {
    private final GiteaClient gitea;
    private final MongoTemplate mongo;
    private final String owner;
    private final String repository;

    public GiteaIssueSyncService(GiteaClient gitea, MongoTemplate mongo,
            @Value("${gitea.repository-owner}") String owner,
            @Value("${gitea.repository-name}") String repository) {
        this.gitea = gitea;
        this.mongo = mongo;
        this.owner = owner.trim();
        this.repository = repository.trim();
    }

    public SyncResult sync() {
        if (owner.isBlank() || repository.isBlank()) {
            throw new ApiException(503, "GITEA_REPOSITORY_OWNER and GITEA_REPOSITORY_NAME must be configured.");
        }
        List<Map> remoteIssues = gitea.issues(owner, repository);
        Instant now = Instant.now();
        int synced = 0;
        int commentsSynced = 0;
        Set<Integer> issueNumbers = new HashSet<>();
        for (Map remote : remoteIssues) {
            int number = number(remote.get("number"));
            String title = string(remote.get("title"));
            if (number < 1 || title.isBlank()) continue;
            issueNumbers.add(number);

            List<String> labels = new ArrayList<>();
            Object rawLabels = remote.get("labels");
            if (rawLabels instanceof List<?> items) {
                for (Object item : items) {
                    if (item instanceof Map<?, ?> label && label.get("name") != null) {
                        labels.add(String.valueOf(label.get("name")));
                    }
                }
            }
            List<String> assignees = new ArrayList<>();
            Object rawAssignees = remote.get("assignees");
            if (rawAssignees instanceof List<?> items) {
                for (Object item : items) {
                    if (item instanceof Map<?, ?> assignee && assignee.get("login") != null) {
                        assignees.add(String.valueOf(assignee.get("login")));
                    }
                }
            }
            String milestone = "";
            Object rawMilestone = remote.get("milestone");
            if (rawMilestone instanceof Map<?, ?> value && value.get("title") != null) {
                milestone = String.valueOf(value.get("title"));
            }
            String state = "closed".equalsIgnoreCase(string(remote.get("state"))) ? "closed" : "open";
            Query query = Query.query(Criteria.where("repositoryOwner").is(owner)
                    .and("repositoryName").is(repository).and("issueNumber").is(number));
            Update update = new Update()
                    .set("repositoryOwner", owner)
                    .set("repositoryName", repository)
                    .set("issueNumber", number)
                    .set("title", title)
                    .set("description", string(remote.get("body")))
                    .set("status", state)
                    .set("url", string(remote.get("html_url")))
                    .set("labels", labels)
                    .set("assignees", assignees)
                    .set("milestone", milestone)
                    .set("giteaUpdatedAt", timestamp(remote.get("updated_at"), now))
                    .set("updatedAt", now)
                    .setOnInsert("createdAt", timestamp(remote.get("created_at"), now))
                    .setOnInsert("triageStatus", "synced")
                    .setOnInsert("triageReason", "Imported from Gitea.");
            mongo.upsert(query, update, Issue.class);
            commentsSynced += syncComments(number, gitea.comments(owner, repository, number), now);
            synced++;
        }
        Query staleIssues = Query.query(Criteria.where("repositoryOwner").is(owner).and("repositoryName").is(repository));
        if (!issueNumbers.isEmpty()) staleIssues.addCriteria(Criteria.where("issueNumber").nin(issueNumbers));
        else if (remoteIssues.isEmpty()) {
            mongo.remove(staleIssues, Issue.class);
            mongo.remove(Query.query(Criteria.where("repositoryOwner").is(owner).and("repositoryName").is(repository)), IssueComment.class);
            return new SyncResult(owner, repository, 0, 0, 0, 0);
        } else return new SyncResult(owner, repository, remoteIssues.size(), synced, commentsSynced, 0);
        long removed = mongo.remove(staleIssues, Issue.class).getDeletedCount();
        Query staleComments = Query.query(Criteria.where("repositoryOwner").is(owner).and("repositoryName").is(repository));
        if (!issueNumbers.isEmpty()) staleComments.addCriteria(Criteria.where("issueNumber").nin(issueNumbers));
        mongo.remove(staleComments, IssueComment.class);
        return new SyncResult(owner, repository, remoteIssues.size(), synced, commentsSynced, (int) removed);
    }

    private int syncComments(int issueNumber, List<Map> remoteComments, Instant now) {
        Set<Long> commentIds = new HashSet<>();
        int synced = 0;
        for (Map remote : remoteComments) {
            long id = longNumber(remote.get("id"));
            if (id < 1) continue;
            commentIds.add(id);
            Object user = remote.get("user");
            String author = user instanceof Map<?, ?> account ? string(account.get("login")) : "";
            Query query = Query.query(Criteria.where("repositoryOwner").is(owner)
                    .and("repositoryName").is(repository).and("issueNumber").is(issueNumber).and("commentId").is(id));
            Update update = new Update()
                    .set("repositoryOwner", owner)
                    .set("repositoryName", repository)
                    .set("issueNumber", issueNumber)
                    .set("commentId", id)
                    .set("body", string(remote.get("body")))
                    .set("author", author)
                    .set("url", string(remote.get("html_url")))
                    .set("updatedAt", timestamp(remote.get("updated_at"), now))
                    .setOnInsert("createdAt", timestamp(remote.get("created_at"), now));
            mongo.upsert(query, update, IssueComment.class);
            synced++;
        }
        Query stale = Query.query(Criteria.where("repositoryOwner").is(owner)
                .and("repositoryName").is(repository).and("issueNumber").is(issueNumber));
        if (!commentIds.isEmpty()) stale.addCriteria(Criteria.where("commentId").nin(commentIds));
        else if (remoteComments.isEmpty()) {
            mongo.remove(stale, IssueComment.class);
            return synced;
        }
        mongo.remove(stale, IssueComment.class);
        return synced;
    }

    private static int number(Object value) {
        return value instanceof Number n ? n.intValue() : 0;
    }

    private static long longNumber(Object value) {
        return value instanceof Number n ? n.longValue() : 0L;
    }

    private static String string(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static Instant timestamp(Object value, Instant fallback) {
        try {
            return value == null ? fallback : Instant.parse(String.valueOf(value));
        } catch (DateTimeParseException e) {
            return fallback;
        }
    }

    public record SyncResult(String repositoryOwner, String repositoryName, int fetched,
            int synced, int commentsSynced, int removed) {}
}
