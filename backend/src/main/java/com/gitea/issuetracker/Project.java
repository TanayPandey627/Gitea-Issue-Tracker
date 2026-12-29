package com.gitea.issuetracker;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.MongoId;
import org.springframework.data.mongodb.core.mapping.FieldType;
import com.fasterxml.jackson.annotation.JsonProperty;

@Document("projects")
public class Project {
    @MongoId(FieldType.OBJECT_ID) private String id;
    private String name;
    private String description = "";
    @Field("createdAt") private Instant createdAt;
    @Field("updatedAt") private Instant updatedAt;
    public Project() {}
    public Project(String name, String description) { this.name=name; this.description=description == null ? "" : description; }
    @JsonProperty("_id") public String getId(){return id;} @JsonProperty("_id") public void setId(String id){this.id=id;}
    public String getName(){return name;} public void setName(String name){this.name=name;}
    public String getDescription(){return description;} public void setDescription(String description){this.description=description;}
    public Instant getCreatedAt(){return createdAt;} public void setCreatedAt(Instant value){this.createdAt=value;}
    public Instant getUpdatedAt(){return updatedAt;} public void setUpdatedAt(Instant value){this.updatedAt=value;}
}
