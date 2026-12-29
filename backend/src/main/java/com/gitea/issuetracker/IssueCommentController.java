package com.gitea.issuetracker;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/issues/{owner}/{repository}/{number}/comments")
public class IssueCommentController {
    private final IssueCommentRepository comments;

    public IssueCommentController(IssueCommentRepository comments) {
        this.comments = comments;
    }

    @GetMapping
    public List<IssueComment> list(@PathVariable String owner, @PathVariable String repository,
            @PathVariable int number) {
        return comments.findByRepositoryOwnerAndRepositoryNameAndIssueNumberOrderByCreatedAtAsc(
                owner, repository, number);
    }
}
