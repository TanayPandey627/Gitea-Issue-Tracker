package com.gitea.issuetracker;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sync/gitea")
public class GiteaIssueSyncController {
    private final GiteaIssueSyncService sync;

    public GiteaIssueSyncController(GiteaIssueSyncService sync) {
        this.sync = sync;
    }

    @PostMapping
    public GiteaIssueSyncService.SyncResult sync() {
        return sync.sync();
    }
}
