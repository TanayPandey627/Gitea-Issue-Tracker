package com.gitea.issuetracker;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/issues")
public class IssueController {
    private final IssueRepository issues;

    public IssueController(IssueRepository issues) {
        this.issues = issues;
    }

    @GetMapping
    public List<Issue> list() {
        return issues.findAllByOrderByUpdatedAtDesc();
    }
}
