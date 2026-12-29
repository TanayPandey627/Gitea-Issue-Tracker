package com.gitea.issuetracker;

import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface IssueCommentRepository extends MongoRepository<IssueComment, String> {
    List<IssueComment> findByRepositoryOwnerAndRepositoryNameAndIssueNumberOrderByCreatedAtAsc(
            String repositoryOwner, String repositoryName, int issueNumber);
}
