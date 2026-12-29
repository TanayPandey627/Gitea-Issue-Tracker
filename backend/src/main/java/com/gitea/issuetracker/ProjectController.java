package com.gitea.issuetracker;

import java.time.Instant;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {
    private final ProjectRepository projects;
    public ProjectController(ProjectRepository projects) { this.projects=projects; }
    @GetMapping public Object list(){ return projects.findAllByOrderByIdDesc(); }
    @GetMapping("/{id}") public Project get(@PathVariable String id){ if(!validId(id)) throw new ApiException(404,"Project not found."); return projects.findById(id).orElseThrow(() -> new ApiException(404,"Project not found.")); }
    @PostMapping public Project create(@RequestBody(required=false) Map<String,Object> body){
        String name=validName(body); Instant now=Instant.now(); Project p=new Project(name, description(body)); p.setCreatedAt(now); p.setUpdatedAt(now); return projects.save(p);
    }
    @PutMapping("/{id}") public Project update(@PathVariable String id,@RequestBody(required=false) Map<String,Object> body){
        Project p=get(id); p.setName(validName(body)); p.setDescription(description(body)); p.setUpdatedAt(Instant.now()); return projects.save(p);
    }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@PathVariable String id){ if(!validId(id)||!projects.existsById(id)) throw new ApiException(404,"Project not found."); projects.deleteById(id); }
    private static String validName(Map<String,Object> body){ Object n=body==null?null:body.get("name"); if(!(n instanceof String s)||s.trim().isEmpty()) throw new ApiException(400,"Project name is required."); return s.trim(); }
    private static String description(Map<String,Object> body){ Object d=body==null?null:body.get("description"); return d instanceof String s?s.trim():""; }
    private static boolean validId(String id){return id!=null&&id.matches("(?i)[a-f0-9]{24}");}
}
