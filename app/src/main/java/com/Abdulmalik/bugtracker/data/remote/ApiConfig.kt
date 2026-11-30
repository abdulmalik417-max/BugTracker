/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: ApiConfig.kt
 * Purpose: Holds the public backend base URL and the application-level workspace filter.
 * Author: Abdulmalik Mohsen
 */
package com.Abdulmalik.bugtracker.data.remote

/** Configuration constants for the shared educational REST backend. */
object ApiConfig {
    /** HTTPS base URL of the public REST API. */
    const val BASE_URL = "https://api.restful-api.dev/"

    /**
     * Application-level filtering identifier.
     *
     * This value is not authentication, authorization, or protection from other
     * API users: the backend is public and shared.
     */
    const val WORKSPACE_KEY = "bugtracker-unit3-abdulmalik-mohsen"
}
