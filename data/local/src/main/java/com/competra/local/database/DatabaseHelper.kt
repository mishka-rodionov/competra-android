package com.competra.local.database

import android.content.Context
import androidx.room.Room

private const val DATABASE_NAME = "competra-db"

class DatabaseHelper(private val context: Context) {

    val db: CompetraDatabase by lazy { createDatabase() }

    fun createDatabase() =
        Room
            .databaseBuilder(context = context, CompetraDatabase::class.java, DATABASE_NAME)
            .addMigrations(MIGRATION_27_28, MIGRATION_32_33, MIGRATION_33_34, MIGRATION_34_35, MIGRATION_35_36, MIGRATION_36_37, MIGRATION_37_38, MIGRATION_38_39, MIGRATION_39_40, MIGRATION_40_41, MIGRATION_42_43, MIGRATION_44_45, MIGRATION_45_46, MIGRATION_46_47, MIGRATION_47_48, MIGRATION_48_49, MIGRATION_49_50, MIGRATION_50_51, MIGRATION_51_52, MIGRATION_52_53, MIGRATION_53_54, MIGRATION_54_55, MIGRATION_55_56, MIGRATION_56_57, MIGRATION_57_58, MIGRATION_58_59, MIGRATION_59_60, MIGRATION_60_61, MIGRATION_61_62, MIGRATION_62_63, MIGRATION_63_64, MIGRATION_64_65, MIGRATION_65_66, MIGRATION_66_67, MIGRATION_67_68, MIGRATION_68_69, MIGRATION_69_70, MIGRATION_70_71, MIGRATION_71_72, MIGRATION_72_73)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

}