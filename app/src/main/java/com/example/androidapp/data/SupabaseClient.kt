package com.example.androidapp.data

import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.storage.Storage
import io.github.jan.supabase.storage.storage

object SupabaseClient {
    // Supabase project reference: ulccxanbjwydxazvwocj
    private const val SUPABASE_URL = "https://ulccxanbjwydxazvwocj.supabase.co"
    // Supabase publishable key
    private const val SUPABASE_ANON_KEY = "sb_publishable_OVECdicED-wL7BFI8NKH6A_v_mOsX6h"

    val client by lazy {
        createSupabaseClient(
            supabaseUrl = SUPABASE_URL,
            supabaseKey = SUPABASE_ANON_KEY
        ) {
            install(Storage)
        }
    }

    val storage by lazy {
        client.storage
    }
}
