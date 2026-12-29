package com.gitea.issuetracker;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/webhooks/gitea")
public class GiteaWebhookController {
    private final GiteaWebhookService service; private final ObjectMapper mapper;
    public GiteaWebhookController(GiteaWebhookService service,ObjectMapper mapper){this.service=service;this.mapper=mapper;}
    @PostMapping public ResponseEntity<Map<String,Object>> receive(@RequestHeader(value="X-Gitea-Event",required=false) String event,@RequestHeader(value="X-Gitea-Event-Type",required=false) String eventType,@RequestHeader(value="X-Gitea-Signature",required=false) String signature,@RequestHeader(value="X-Hub-Signature-256",required=false) String hub, @RequestBody byte[] raw) throws Exception {
        if((signature==null||signature.isBlank())&&hub!=null) signature=hub.replaceFirst("^sha256=","");
        JsonNode payload; try{payload=mapper.readTree(raw);}catch(Exception e){throw new ApiException(400,"Webhook payload must be a JSON object.");}
        GiteaWebhookService.Result result=service.process(event,eventType,signature,raw,payload);return ResponseEntity.status(result.statusCode()).body(result.body());
    }
}
