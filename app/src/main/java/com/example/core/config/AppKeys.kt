package com.example.core.config

import com.example.BuildConfig

/**
 * Centrally manages all API keys and configuration credentials for the Tariki Application.
 * 
 * Secure Architecture:
 * - All values are read from `BuildConfig`, which are injected via the .env file.
 * - NO hardcoded secrets should be present in this file or anywhere in the source code.
 */
object AppKeys {

    // 1. Supabase credentials
    val SUPABASE_URL: String = BuildConfig.SUPABASE_URL
    val SUPABASE_ANON_KEY: String = BuildConfig.SUPABASE_ANON_KEY

    // 2. Google Maps API Key
    val GOOGLE_MAPS_API_KEY: String = BuildConfig.GOOGLE_MAPS_API_KEY

    // 3. Gemini AI API Key
    val GEMINI_API_KEY: String = BuildConfig.GEMINI_API_KEY

    // 4. Backblaze B2 (Storage) credentials
    val B2_KEY_ID: String = BuildConfig.B2_KEY_ID
    val B2_APPLICATION_KEY: String = BuildConfig.B2_APPLICATION_KEY
    val B2_BUCKET_ID: String = BuildConfig.B2_BUCKET_ID
    val B2_BUCKET_NAME: String = BuildConfig.B2_BUCKET_NAME
    val B2_ENDPOINT: String = BuildConfig.B2_ENDPOINT

    // 5. Cloudflare Worker URL for public photo viewing
    val CF_WORKER_URL: String = BuildConfig.CF_WORKER_URL

    // 6. Google OAuth Web Client ID
    val GOOGLE_WEB_CLIENT_ID: String = BuildConfig.GOOGLE_WEB_CLIENT_ID
}
