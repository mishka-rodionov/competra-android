package com.competra.local.entities.diary

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Шаблон недели (этап 3д); плановые по дням недели — JSON в [sessionsJson]. */
@Entity(
    tableName = "plan_templates",
    indices = [
        Index(name = "idx_plan_templates_unsynced", value = ["isSynced"]),
        Index(name = "idx_plan_templates_remote", value = ["remoteId"])
    ]
)
data class PlanTemplateEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val remoteId: Long? = null,
    val title: String,
    val sessionsJson: String,
    // Поля синхронизации
    val isSynced: Boolean = false,
    val lastModified: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val serverUpdatedAt: Long? = null,
    val syncError: String? = null
)
