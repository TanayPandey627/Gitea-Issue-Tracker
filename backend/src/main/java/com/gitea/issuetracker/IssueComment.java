package com.gitea.issuetracker;

import java.time.Instant;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.MongoId;
import org.springframework.data.mongodb.core.mapping.FieldType;
import com.fasterxml.jackson.annotation.JsonProperty;

@Document("issue_comments")
@CompoundIndex(name="repository_issue_comment_unique", def="{'repositoryOwner':1,'repositoryName':1,'issueNumber':1,'commentId':1}", unique=true)
public class IssueComment {
    @MongoId(FieldType.OBJECT_ID) private String id;
    private String repositoryOwner, repositoryName;
    private int issueNumber;
    private long commentId;
    private String body="", author="", url="";
    private Instant createdAt, updatedAt;

    @JsonProperty("_id") public String getId(){return id;} @JsonProperty("_id") public void setId(String value){id=value;}
    public String getRepositoryOwner(){return repositoryOwner;} public void setRepositoryOwner(String value){repositoryOwner=value;}
    public String getRepositoryName(){return repositoryName;} public void setRepositoryName(String value){repositoryName=value;}
    public int getIssueNumber(){return issueNumber;} public void setIssueNumber(int value){issueNumber=value;}
    public long getCommentId(){return commentId;} public void setCommentId(long value){commentId=value;}
    public String getBody(){return body;} public void setBody(String value){body=value;}
    public String getAuthor(){return author;} public void setAuthor(String value){author=value;}
    public String getUrl(){return url;} public void setUrl(String value){url=value;}
    public Instant getCreatedAt(){return createdAt;} public void setCreatedAt(Instant value){createdAt=value;}
    public Instant getUpdatedAt(){return updatedAt;} public void setUpdatedAt(Instant value){updatedAt=value;}
}
