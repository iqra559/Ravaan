package com.example.mdaproject.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;

/** A stop at its position in a direction. */
@Entity(tableName = "route_stop",
        primaryKeys = {"directionId", "sequenceNo"},
        foreignKeys = {
                @ForeignKey(entity = Stop.class, parentColumns = "stopId", childColumns = "stopId"),
                @ForeignKey(entity = RoutePoint.class,
                        parentColumns = {"directionId", "pointSequence"},
                        childColumns = {"directionId", "anchorPointSequence"})},
        indices = {@Index("stopId"), @Index({"directionId", "anchorPointSequence"})})
public class RouteStop {

    @NonNull
    public String directionId = "";
    public int sequenceNo;
    @NonNull
    public String stopId = "";
    public int anchorPointSequence;
    public boolean isKeyStop;
    public Integer dwellOverrideSeconds;
}
