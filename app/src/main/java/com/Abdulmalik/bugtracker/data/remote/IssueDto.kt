/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: IssueDto.kt
 * Purpose: Maps issue data to and from remote JSON while safely ignoring unrelated backend objects.
 * Author: Abdulmalik Mohsen
 */
package com.Abdulmalik.bugtracker.data.remote

import com.Abdulmalik.bugtracker.data.local.IssuePriority
import com.Abdulmalik.bugtracker.data.local.IssueStatus
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Payload data stored inside the backend object. */
@Serializable
data class IssueDataDto(
    val workspace: String,
    val clientIssueId: String,
    val description: String,
    val priority: String,
    val status: String,
    val createdAt: Long,
    val updatedAt: Long,
)

/** Request body used for remote create and update operations. */
@Serializable
data class IssueRequestDto(
    val name: String,
    val data: IssueDataDto,
)

/** Loosely typed backend object; the data field may have any shape. */
@Serializable
data class RemoteObjectDto(
    val id: String? = null,
    val name: String? = null,
    val data: JsonElement? = null,
)

/** Validated application model converted from a backend object. */
data class RemoteIssue(
    val remoteId: String,
    val clientIssueId: String,
    val title: String,
    val description: String,
    val priority: IssuePriority,
    val status: IssueStatus,
    val createdAt: Long,
    val updatedAt: Long,
)

/** Builds the remote request body for an issue. */
fun buildIssueRequest(
    clientIssueId: String,
    title: String,
    description: String,
    priority: IssuePriority,
    status: IssueStatus,
    createdAt: Long,
    updatedAt: Long,
): IssueRequestDto = IssueRequestDto(
    name = title,
    data = IssueDataDto(
        workspace = ApiConfig.WORKSPACE_KEY,
        clientIssueId = clientIssueId,
        description = description,
        priority = priority.name,
        status = status.name,
        createdAt = createdAt,
        updatedAt = updatedAt,
    ),
)

/** Converts a backend object into an application model, or null when it is not a valid workspace issue. */
fun RemoteObjectDto.toRemoteIssue(): RemoteIssue? {
    val remoteId = id?.takeIf { it.isNotBlank() } ?: return null
    val values = data as? JsonObject ?: return null
    if (values.text("workspace") != ApiConfig.WORKSPACE_KEY) return null

    val clientIssueId = values.text("clientIssueId") ?: return null
    val title = name?.takeIf { it.isNotBlank() } ?: values.text("title") ?: return null
    val priority = values.text("priority")?.let { raw ->
        runCatching { IssuePriority.valueOf(raw) }.getOrNull()
    } ?: IssuePriority.MEDIUM
    val status = values.text("status")?.let { raw ->
        runCatching { IssueStatus.valueOf(raw) }.getOrNull()
    } ?: IssueStatus.OPEN
    val createdAt = values.number("createdAt") ?: 0L

    return RemoteIssue(
        remoteId = remoteId,
        clientIssueId = clientIssueId,
        title = title,
        description = values.text("description").orEmpty(),
        priority = priority,
        status = status,
        createdAt = createdAt,
        updatedAt = values.number("updatedAt") ?: createdAt,
    )
}

private fun JsonObject.text(key: String): String? =
    (this[key] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }

private fun JsonObject.number(key: String): Long? =
    (this[key] as? JsonPrimitive)?.content?.toLongOrNull()
