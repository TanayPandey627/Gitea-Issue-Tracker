package com.gitea.issuetracker;
import java.util.Map;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/health")
public class HealthController {
    private final MongoTemplate mongo;
    public HealthController(MongoTemplate mongo){this.mongo=mongo;}
    @GetMapping public Map<String,String> health(){ try { mongo.getDb().runCommand(new org.bson.Document("ping",1)); return Map.of("status","ok","database","connected"); } catch(Exception e){ return Map.of("status","unavailable","database","disconnected"); } }
}
