package com.mercados.app.data.entity.provenance

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "product_match_review",
    indices = [Index(value = ["receiptItemId"])]
)
data class ProductMatchReviewEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val receiptItemId: Long,
    val candidateProductId: Long?,

    val score: Double?,
    val reason: String?,

    val status: String,           // pending, accepted, rejected
    val reviewedAt: String?,
    val reviewerType: String?     // user, algorithm
)

@Entity(
    tableName = "data_quality_issue",
    indices = [Index(value = ["entityType", "entityId"])]
)
data class DataQualityIssueEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val entityType: String,
    val entityId: Long,

    val issueCode: String,
    val severity: String,

    val description: String?,
    val detectedAt: String,
    val resolvedAt: String?
)

@Entity(
    tableName = "product_identity_history",
    indices = [Index(value = ["receiptItemId"])]
)
data class ProductIdentityHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val receiptItemId: Long,
    val oldProductId: Long?,
    val newProductId: Long?,

    val reason: String?,
    val changedAt: String,
    val changedBy: String?
)
