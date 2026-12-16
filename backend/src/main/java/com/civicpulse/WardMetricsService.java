package com.civicpulse;

import java.util.*;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;
import static com.civicpulse.Contracts.*;

@Service
public class WardMetricsService {
    public record WardMetrics(String ward,long openCount,long resolvedCount,long rejectedCount,
        long totalMicroBountiesPaise,Double averageSlaTurnaroundHours,List<HeatCell> heatmap) {}
    private final MongoTemplate mongo;
    private final WardRepository wards;
    public WardMetricsService(MongoTemplate mongo,WardRepository wards) {this.mongo=mongo;this.wards=wards;}
    public WardMetrics metrics(String ward) {
        if(!wards.existsById(ward)) throw new ApiException(org.springframework.http.HttpStatus.NOT_FOUND,"WARD_NOT_FOUND","Ward not found.");
        List<Document> pipeline=List.of(new Document("$match",new Document("ward",ward)),Document.parse("""
            {"$group":{"_id":"$ward",
              "openCount":{"$sum":{"$cond":[{"$in":["$status",["REPORTED","VERIFIED","IN_PROGRESS","PENDING_APPROVAL"]]},1,0]}},
              "resolvedCount":{"$sum":{"$cond":[{"$eq":["$status","RESOLVED"]},1,0]}},
              "rejectedCount":{"$sum":{"$cond":[{"$eq":["$status","REJECTED"]},1,0]}},
              "totalMicroBountiesPaise":{"$sum":{"$sum":"$contributions.amountPaise"}},
              "averageSlaTurnaroundHours":{"$avg":{"$cond":[{"$and":[{"$eq":["$status","RESOLVED"]},{"$ne":["$resolvedAt",null]}]},
                {"$divide":[{"$subtract":["$resolvedAt","$createdAt"]},3600000]},null]}}
            }}
            """));
        Document d=mongo.getCollection("issues").aggregate(pipeline).first();
        return new WardMetrics(ward,number(d,"openCount"),number(d,"resolvedCount"),number(d,"rejectedCount"),
            number(d,"totalMicroBountiesPaise"),d==null||d.get("averageSlaTurnaroundHours")==null?null:((Number)d.get("averageSlaTurnaroundHours")).doubleValue(),heatmap(ward));
    }
    private long number(Document d,String key) {return d==null?0:((Number)d.get(key)).longValue();}
    public List<HeatCell> heatmap(String ward) {
        Document match=new Document("status",new Document("$in",List.of("REPORTED","VERIFIED","IN_PROGRESS","PENDING_APPROVAL")));
        if(ward!=null&&!ward.isBlank()) match.append("ward",ward.trim());
        List<Document> pipeline=List.of(new Document("$match",match),Document.parse("""
            {"$project":{"ward":1,"lng":{"$round":[{"$arrayElemAt":["$location.coordinates",0]},3]},
                "lat":{"$round":[{"$arrayElemAt":["$location.coordinates",1]},3]}}}
            """),Document.parse("""
            {"$group":{"_id":{"ward":"$ward","lng":"$lng","lat":"$lat"},"count":{"$sum":1}}}
            """),new Document("$sort",new Document("count",-1).append("_id.ward",1).append("_id.lng",1).append("_id.lat",1)),new Document("$limit",2000));
        List<HeatCell> cells=new ArrayList<>();
        mongo.getCollection("issues").aggregate(pipeline).forEach(d->{
            Document key=d.get("_id",Document.class);
            cells.add(new HeatCell(key.getString("ward"),((Number)key.get("lng")).doubleValue(),((Number)key.get("lat")).doubleValue(),((Number)d.get("count")).longValue()));
        });
        return cells;
    }
}
