package com.gitea.issuetracker;

import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface IssueRepository extends MongoRepository<Issue, String> {
    List<Issue> findAllByOrderByUpdatedAtDesc();
}
