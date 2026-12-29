package com.gitea.issuetracker;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.MongoId;
import org.springframework.data.mongodb.core.mapping.FieldType;
import com.fasterxml.jackson.annotation.JsonProperty;

@Document("issues")
@CompoundIndex(name="repositoryOwner_1_repositoryName_1_issueNumber_1", def="{'repositoryOwner':1,'repositoryName':1,'issueNumber':1}", unique=true)
public class Issue {
    @MongoId(FieldType.OBJECT_ID) private String id;
    private String repositoryOwner, repositoryName;
    private int issueNumber;
    private String title, description="", status="open", url="";
    private List<String> labels=new ArrayList<>();
    private List<String> assignees=new ArrayList<>();
    private String milestone="", triageStatus="pending", triageReason="";
    private Instant giteaUpdatedAt, createdAt, updatedAt;
    @JsonProperty("_id") public String getId(){return id;} @JsonProperty("_id") public void setId(String v){id=v;}
    public String getRepositoryOwner(){return repositoryOwner;} public void setRepositoryOwner(String v){repositoryOwner=v;}
    public String getRepositoryName(){return repositoryName;} public void setRepositoryName(String v){repositoryName=v;}
    public int getIssueNumber(){return issueNumber;} public void setIssueNumber(int v){issueNumber=v;}
    public String getTitle(){return title;} public void setTitle(String v){title=v;}
    public String getDescription(){return description;} public void setDescription(String v){description=v;}
    public String getStatus(){return status;} public void setStatus(String v){status=v;}
    public String getUrl(){return url;} public void setUrl(String v){url=v;}
    public List<String> getLabels(){return labels;} public void setLabels(List<String> v){labels=v;}
    public List<String> getAssignees(){return assignees;} public void setAssignees(List<String> v){assignees=v;}
    public String getMilestone(){return milestone;} public void setMilestone(String v){milestone=v;}
    public String getTriageStatus(){return triageStatus;} public void setTriageStatus(String v){triageStatus=v;}
    public String getTriageReason(){return triageReason;} public void setTriageReason(String v){triageReason=v;}
    public Instant getGiteaUpdatedAt(){return giteaUpdatedAt;} public void setGiteaUpdatedAt(Instant v){giteaUpdatedAt=v;}
    public Instant getCreatedAt(){return createdAt;} public void setCreatedAt(Instant v){createdAt=v;}
    public Instant getUpdatedAt(){return updatedAt;} public void setUpdatedAt(Instant v){updatedAt=v;}
}
