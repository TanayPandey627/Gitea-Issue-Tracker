package com.gitea.issuetracker;

import com.fasterxml.jackson.databind.JsonNode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

@Service
public class GiteaWebhookService {
    private static final Set<String> ISSUE_ACTIONS=Set.of("opened","edited","reopened","closed","deleted");
    private static final Set<String> ISSUE_METADATA_EVENTS=Set.of("issue_assign","issue_label","issue_milestone");
    private static final Set<String> ISSUE_METADATA_ACTIONS=Set.of("assigned","unassigned","label_updated","label_cleared","milestoned","demilestoned");
    private final String secret; private final MongoTemplate mongo; private final GiteaClient gitea; private final IssueTriageService triage;
    public GiteaWebhookService(@Value("${gitea.webhook-secret}") String secret,MongoTemplate mongo,GiteaClient gitea,IssueTriageService triage){this.secret=secret;this.mongo=mongo;this.gitea=gitea;this.triage=triage;}
    public Result process(String event,String eventType,String signature,byte[] raw,JsonNode payload) throws Exception {
        verify(signature,raw);
        String type=eventType==null?"":eventType;
        if("issue_comment".equals(event)||"issue_comment".equals(type)) return issueComment(payload);
        if(ISSUE_METADATA_EVENTS.contains(type)||ISSUE_METADATA_ACTIONS.contains(text(payload,"action"))) return refreshIssue(payload);
        if("issues".equals(event)||"issues".equals(type)) return issue(payload);
        if("pull_request".equals(event)) return pullRequest(event,payload);
        return ok(Map.of("received",true,"processed",false,"message","Gitea event '"+(event==null?"unknown":event)+"' is ignored."));
    }
    private void verify(String signature,byte[] raw) throws Exception {
        if(secret.isBlank()) throw new ApiException(503,"GITEA_WEBHOOK_SECRET is not configured.");
        if(signature==null||!signature.matches("(?i)[a-f0-9]{64}")) throw new ApiException(401,"Missing or invalid Gitea webhook signature.");
        Mac mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));
        byte[] expected=mac.doFinal(raw),received=HexFormat.of().parseHex(signature); if(!MessageDigest.isEqual(expected,received)) throw new ApiException(401,"Invalid Gitea webhook signature.");
    }
    private Result issue(JsonNode p) throws Exception {
        if(p==null||!p.isObject()) throw new ApiException(400,"Webhook payload must be a JSON object.");
        String action=text(p,"action"); if(action.isBlank()) throw new ApiException(400,"Issue webhook payload must include an action.");
        JsonNode issue=p.path("issue"); JsonNode repo=p.path("repository");
        String owner=first(text(repo.path("owner"),"login"),text(repo.path("owner"),"username"),text(repo.path("owner"),"name"));
        String name=text(repo,"name"); int number=issue.path("number").asInt(p.path("number").asInt());
        if("deleted".equals(action)) {
            if(owner.isBlank()||name.isBlank()||number<1) throw new ApiException(400,"Deleted issue webhook is missing repository or issue number.");
            Query deleted=issueQuery(owner,name,number);
            mongo.remove(deleted,Issue.class);
            mongo.remove(Query.query(Criteria.where("repositoryOwner").is(owner.trim()).and("repositoryName").is(name.trim()).and("issueNumber").is(number)),IssueComment.class);
            return ok(Map.of("received",true,"processed",true,"action","deleted","issueNumber",number));
        }
        if(!ISSUE_ACTIONS.contains(action)) return ok(Map.of("received",true,"processed",false,"message","Issue action '"+action+"' is ignored."));
        JsonNode pullRequest=issue.path("pull_request"); if(issue.path("is_pull").asBoolean(false)||pullRequest.isObject()) return ok(Map.of("received",true,"processed",false,"message","Pull request issue event ignored."));
        String title=text(issue,"title");
        if(owner.isBlank()||name.isBlank()||number<1||title.isBlank()) throw new ApiException(400,"Issue webhook is missing a valid repository, issue number, or title.");
        String status=("closed".equals(text(issue,"state"))||"closed".equals(action))?"closed":"open"; Instant now=Instant.now();
        Query q=issueQuery(owner,name,number);
        Update u=new Update().set("repositoryOwner",owner.trim()).set("repositoryName",name.trim()).set("issueNumber",number).set("title",title.trim()).set("description",text(issue,"body")).set("status",status).set("url",first(text(issue,"html_url"),text(issue,"url"))).set("labels",names(issue.path("labels"),"name")).set("assignees",names(issue.path("assignees"),"login")).set("milestone",text(issue.path("milestone"),"title")).set("triageStatus",status.equals("closed")?"skipped":"pending").set("triageReason",status.equals("closed")?"Closed issues are not automatically triaged.":"").set("updatedAt",now).setOnInsert("createdAt",now);
        mongo.upsert(q,u,Issue.class);
        if(status.equals("closed")) return ok(Map.of("received",true,"processed",true,"issue",Map.of("repositoryOwner",owner,"repositoryName",name,"issueNumber",number,"triageStatus","skipped")));
        try {
            GiteaClient.Options options=gitea.options(owner,name); IssueTriageService.Result choice=triage.classify(newIssue(owner,name,number,title,text(issue,"body")),options.labels(),options.milestones());
            Map<Integer,Map> byId=new HashMap<>(); Map<String,Map> byName=new HashMap<>(); for(Map label:options.labels()){if(label.get("id") instanceof Number n)byId.put(n.intValue(),label);byName.put(String.valueOf(label.get("name")).toLowerCase(),label);}
            LinkedHashMap<Object,Map> finalLabels=new LinkedHashMap<>(); JsonNode current=issue.path("labels"); if(current.isArray()) for(JsonNode label:current){Map x=null;if(label.has("id"))x=byId.get(label.path("id").asInt());if(x==null)x=byName.get(text(label,"name").isBlank()?label.asText().toLowerCase():text(label,"name").toLowerCase());if(x!=null)finalLabels.put(x.get("id"),x);}
            for(Map x:choice.labels())finalLabels.put(x.get("id"),x); gitea.update(owner,name,number,new ArrayList<>(finalLabels.values()),choice.milestone());
            List<String> labelNames=finalLabels.values().stream().map(x->String.valueOf(x.get("name"))).toList(); String milestone=choice.milestone()==null?text(issue.path("milestone"),"title"):String.valueOf(choice.milestone().get("title"));
            mongo.updateFirst(q,new Update().set("labels",labelNames).set("milestone",milestone).set("triageStatus","completed").set("triageReason",choice.reason()).set("giteaUpdatedAt",Instant.now()).set("updatedAt",Instant.now()),Issue.class);
            return ok(Map.of("received",true,"processed",true,"issue",Map.of("repositoryOwner",owner,"repositoryName",name,"issueNumber",number,"triageStatus","completed","labels",labelNames,"milestone",milestone)));
        } catch(Exception e){String msg=e.getMessage()==null?"Triage failed.":e.getMessage();if(msg.length()>500)msg=msg.substring(0,500);mongo.updateFirst(q,new Update().set("triageStatus","failed").set("triageReason",msg).set("updatedAt",Instant.now()),Issue.class);throw e;}
    }
    private Result refreshIssue(JsonNode p) {
        JsonNode issue=p.path("issue"),repo=p.path("repository");
        String owner=first(text(repo.path("owner"),"login"),text(repo.path("owner"),"username"),text(repo.path("owner"),"name"));
        String name=text(repo,"name"); int number=issue.path("number").asInt(p.path("number").asInt());
        JsonNode pullRequest=issue.path("pull_request");
        if(issue.path("is_pull").asBoolean(false)||pullRequest.isObject()) return ok(Map.of("received",true,"processed",false,"message","Pull request issue event ignored."));
        if(owner.isBlank()||name.isBlank()||number<1) throw new ApiException(400,"Issue metadata webhook is missing repository or issue number.");
        Map remote=gitea.issue(owner,name,number); Instant now=Instant.now();
        Query q=issueQuery(owner,name,number);
        Object milestone=remote.get("milestone"); String milestoneTitle=milestone instanceof Map<?,?> m&&m.get("title")!=null?String.valueOf(m.get("title")):"";
        mongo.upsert(q,new Update().set("repositoryOwner",owner.trim()).set("repositoryName",name.trim()).set("issueNumber",number)
                .set("title",remote.getOrDefault("title","")).set("description",remote.getOrDefault("body",""))
                .set("status",remote.getOrDefault("state","open")).set("url",remote.getOrDefault("html_url",""))
                .set("labels",mapNames(remote.get("labels"),"name")).set("assignees",mapNames(remote.get("assignees"),"login"))
                .set("milestone",milestoneTitle).set("giteaUpdatedAt",now).set("updatedAt",now)
                .setOnInsert("createdAt",now).setOnInsert("triageStatus","synced").setOnInsert("triageReason","Synced from Gitea."),Issue.class);
        return ok(Map.of("received",true,"processed",true,"issueNumber",number,"event",text(p,"action")));
    }
    private Result issueComment(JsonNode p) {
        if(p==null||!p.isObject()) throw new ApiException(400,"Webhook payload must be a JSON object.");
        String action=text(p,"action"); JsonNode issue=p.path("issue"),repo=p.path("repository"),comment=p.path("comment");
        String owner=first(text(repo.path("owner"),"login"),text(repo.path("owner"),"username"),text(repo.path("owner"),"name"));
        String name=text(repo,"name"); int number=issue.path("number").asInt(p.path("number").asInt()); long commentId=comment.path("id").asLong();
        if(p.path("is_pull").asBoolean(false)||issue.path("is_pull").asBoolean(false)||issue.path("pull_request").isObject()) return ok(Map.of("received",true,"processed",false,"message","Pull request comment ignored."));
        if(owner.isBlank()||name.isBlank()||number<1||commentId<1||!Set.of("created","edited","deleted").contains(action)) throw new ApiException(400,"Issue comment webhook is missing valid issue or comment details.");
        Query q=Query.query(Criteria.where("repositoryOwner").is(owner.trim()).and("repositoryName").is(name.trim()).and("issueNumber").is(number).and("commentId").is(commentId));
        if("deleted".equals(action)) mongo.remove(q,IssueComment.class);
        else {
            Instant now=Instant.now(); JsonNode user=comment.path("user");
            mongo.upsert(q,new Update().set("repositoryOwner",owner.trim()).set("repositoryName",name.trim()).set("issueNumber",number).set("commentId",commentId)
                    .set("body",text(comment,"body")).set("author",first(text(user,"login"),text(user,"username")))
                    .set("url",first(text(comment,"html_url"),text(comment,"url"))).set("updatedAt",now).setOnInsert("createdAt",now),IssueComment.class);
        }
        return ok(Map.of("received",true,"processed",true,"action",action,"issueNumber",number,"commentId",commentId));
    }
    private Result pullRequest(String event,JsonNode p){
        if(p==null||!p.isObject()) throw new ApiException(400,"Webhook payload must be a JSON object.");
        JsonNode pr=p.path("pull_request"),repo=p.path("repository");String action=text(p,"action");String name=text(repo,"name"),owner=first(text(repo.path("owner"),"login"),text(repo.path("owner"),"username"));int number=pr.path("number").asInt();String title=text(pr,"title"),author=first(text(pr.path("user"),"login"),text(pr.path("user"),"username"));
        if(repo.isMissingNode()||pr.isMissingNode()||action.isBlank())throw new ApiException(400,"Payload must include repository, pull_request, and action.");
        if(name.isBlank()||owner.isBlank()||number<1||title.isBlank()||author.isBlank())throw new ApiException(400,"Pull request payload is missing valid repository or pull request details.");
        if(!Set.of("opened","synchronized").contains(action))return ok(Map.of("received",true,"processed",false,"message","Pull request action '"+action+"' is ignored."));
        Map<String,Object> details=new LinkedHashMap<>();details.put("repositoryName",name);details.put("repositoryOwner",owner);details.put("pullRequestNumber",number);details.put("pullRequestTitle",title);details.put("pullRequestAuthor",author);details.put("action",action);return ok(Map.of("received",true,"processed",true,"pullRequest",details));
    }
    private Issue newIssue(String owner,String repo,int number,String title,String description){Issue i=new Issue();i.setRepositoryOwner(owner);i.setRepositoryName(repo);i.setIssueNumber(number);i.setTitle(title);i.setDescription(description);return i;}
    private static Query issueQuery(String owner,String repo,int number){return Query.query(Criteria.where("repositoryOwner").is(owner.trim()).and("repositoryName").is(repo.trim()).and("issueNumber").is(number));}
    private static List<String> names(JsonNode values,String field){List<String> result=new ArrayList<>();if(values!=null&&values.isArray())for(JsonNode value:values){String name=text(value,field);if(!name.isBlank())result.add(name);}return result;}
    private static List<String> mapNames(Object values,String field){List<String> result=new ArrayList<>();if(values instanceof List<?> items)for(Object item:items)if(item instanceof Map<?,?> map&&map.get(field)!=null)result.add(String.valueOf(map.get(field)));return result;}
    private static String text(JsonNode n,String key){JsonNode v=n==null?null:n.get(key);return v==null||v.isNull()?"":v.asText("");}
    private static String first(String...values){for(String v:values)if(v!=null&&!v.isBlank())return v;return "";}
    private static Result ok(Map<String,Object> body){return new Result(200,body);}
    public record Result(int statusCode,Map<String,Object> body){}
}
