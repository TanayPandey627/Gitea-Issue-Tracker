package com.gitea.issuetracker;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class GiteaClient {
    private final RestClient client; private final String token;
    public GiteaClient(@Value("${gitea.base-url}") String base,@Value("${gitea.token}") String token){
        this.token=token; client=RestClient.builder().baseUrl(base.replaceAll("/$", "")).defaultHeader("Authorization","token "+token).defaultHeader("Accept","application/json").build();
    }
    private void requireToken(){if(token.isBlank())throw new IllegalStateException("GITEA_TOKEN is not configured.");}
    private String path(String owner,String repo){return "/api/v1/repos/"+enc(owner)+"/"+enc(repo);}
    private String enc(String s){return URLEncoder.encode(s,StandardCharsets.UTF_8).replace("+","%20");}
    public Options options(String owner,String repo){
        requireToken();
        List<Map> labels=client.get().uri(path(owner,repo)+"/labels?limit=50").retrieve().body(List.class);
        List<Map> milestones=client.get().uri(path(owner,repo)+"/milestones?state=open&limit=50").retrieve().body(List.class);
        return new Options(labels==null?List.of():labels,milestones==null?List.of():milestones);
    }
    public List<Map> issues(String owner,String repo){
        requireToken();
        List<Map> result=new ArrayList<>();
        for(int page=1;;page++){
            List<Map> batch=client.get().uri(path(owner,repo)+"/issues?state=all&type=issues&limit=50&page="+page).retrieve().body(List.class);
            if(batch==null||batch.isEmpty()) break;
            result.addAll(batch);
            if(batch.size()<50) break;
        }
        return result;
    }
    public Map issue(String owner,String repo,int number){
        requireToken();
        return client.get().uri(path(owner,repo)+"/issues/"+number).retrieve().body(Map.class);
    }
    public List<Map> comments(String owner,String repo,int number){
        requireToken();
        List<Map> result=new ArrayList<>();
        for(int page=1;;page++){
            List<Map> batch=client.get().uri(path(owner,repo)+"/issues/"+number+"/comments?limit=50&page="+page).retrieve().body(List.class);
            if(batch==null||batch.isEmpty()) break;
            result.addAll(batch);
            if(batch.size()<50) break;
        }
        return result;
    }
    public void update(String owner,String repo,int number,List<Map> labels,Map milestone){
        requireToken();
        String base=path(owner,repo)+"/issues/"+number;
        if(!labels.isEmpty()) client.post().uri(base+"/labels").contentType(MediaType.APPLICATION_JSON).body(Map.of("labels",labels.stream().map(x->x.get("id")).toList())).retrieve().toBodilessEntity();
        if(milestone!=null) client.patch().uri(base).contentType(MediaType.APPLICATION_JSON).body(Map.of("milestone",milestone.get("id"))).retrieve().toBodilessEntity();
    }
    public record Options(List<Map> labels,List<Map> milestones){}
}
