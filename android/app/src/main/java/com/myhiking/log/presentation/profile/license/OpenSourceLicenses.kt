package com.myhiking.log.presentation.profile.license

import androidx.annotation.RawRes
import androidx.annotation.StringRes
import com.myhiking.log.R

sealed interface LicenseText {
    data class Raw(@RawRes val id: Int) : LicenseText

    // shipped inside a library aar, e.g. naver map sdk
    data class Assets(val paths: List<String>) : LicenseText
}

data class OpenSourceLicense(
    val id: String,
    val name: String,
    val owner: String,
    val copyright: String,
    @StringRes val licenseName: Int,
    val text: LicenseText
)

data class LicenseGroup(@StringRes val title: Int, val items: List<OpenSourceLicense>)

private val Apache = LicenseText.Raw(R.raw.license_apache_2_0)

// new dependency -> add a row here
val openSourceLicenseGroups = listOf(
    LicenseGroup(
        R.string.licenses_group_font,
        listOf(
            OpenSourceLicense("jua", "Jua", "The Jua Project Authors", "Copyright 2018 The Jua Project Authors", R.string.license_ofl, LicenseText.Raw(R.raw.license_ofl_jua))
        )
    ),
    LicenseGroup(
        R.string.licenses_group_map,
        listOf(
            OpenSourceLicense("naver-map", "NAVER Map SDK", "NAVER Corp.", "Copyright NAVER Corp.", R.string.license_naver_notice,
                LicenseText.Assets(listOf("navermap-sdk/LICENSE", "navermap-sdk/NOTICE"))
            )
        )
    ),
    LicenseGroup(
        R.string.licenses_group_library,
        listOf(
            OpenSourceLicense("androidx", "AndroidX · Jetpack Compose", "Google", "Copyright The Android Open Source Project", R.string.license_apache, Apache),
            OpenSourceLicense("room-work", "Room · WorkManager", "Google", "Copyright The Android Open Source Project", R.string.license_apache, Apache),
            OpenSourceLicense("hilt", "Dagger Hilt", "Google", "Copyright The Dagger Authors", R.string.license_apache, Apache),
            OpenSourceLicense("kotlin", "Kotlin · kotlinx", "JetBrains", "Copyright JetBrains s.r.o. and Kotlin contributors", R.string.license_apache, Apache),
            OpenSourceLicense("ktor", "Ktor", "JetBrains", "Copyright JetBrains s.r.o. and contributors", R.string.license_apache, Apache),
            OpenSourceLicense("supabase-kt", "supabase-kt", "Jan Tennert", "Copyright (c) 2025 Jan Tennert", R.string.license_mit, LicenseText.Raw(R.raw.license_mit_supabase_kt)),
            OpenSourceLicense("okhttp", "OkHttp", "Square", "Copyright Square, Inc.", R.string.license_apache, Apache),
            OpenSourceLicense("coil", "Coil", "Coil Contributors", "Copyright Coil Contributors", R.string.license_apache, Apache)
        )
    )
)

fun findOpenSourceLicense(id: String): OpenSourceLicense? =
    openSourceLicenseGroups.firstNotNullOfOrNull { group -> group.items.firstOrNull { it.id == id } }

// license files are hard wrapped at ~76 cols -> rejoin lines so they wrap to the screen
fun licenseParagraphs(text: String): List<String> =
    text.replace("\r\n", "\n")
        .split(Regex("\n\\s*\n"))
        // drop ----- / ===== divider lines
        .map { block -> block.lines().filter { line -> line.any { it.isLetterOrDigit() } }.joinToString(" ") { it.trim() } }
        .filter { it.isNotEmpty() }
