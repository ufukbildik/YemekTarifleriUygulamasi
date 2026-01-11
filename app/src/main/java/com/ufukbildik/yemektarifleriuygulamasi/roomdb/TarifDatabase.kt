package com.ufukbildik.yemektarifleriuygulamasi.roomdb

import androidx.room.Database
import androidx.room.RoomDatabase
import com.ufukbildik.yemektarifleriuygulamasi.model.Tarif

@Database(entities = [Tarif::class], version = 1, exportSchema = false)
abstract class TarifDatabase : RoomDatabase() {
    abstract fun tarifDao(): TarifDAO
}