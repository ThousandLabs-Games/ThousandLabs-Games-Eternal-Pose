package com.thousandlabs.eternalpose.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateOf
import org.json.JSONArray

/** Réglages. Chaque fonction importante peut être désactivée. Ne jamais renommer une clé existante. */
object Prefs {
    private lateinit var sp: SharedPreferences

    // valeurs observées par l'interface
    val theme = mutableStateOf(0)            // 0 système, 1 clair, 2 sombre
    val showHidden = mutableStateOf(false)
    val folderSizes = mutableStateOf(false)
    val explanations = mutableStateOf(true)
    val confirmDelete = mutableStateOf(true)
    val useTrash = mutableStateOf(true)
    val trashDays = mutableStateOf(30)
    val shizuku = mutableStateOf(true)
    val sort = mutableStateOf(0)             // 0 nom, 1 date, 2 taille, 3 type
    val sortDesc = mutableStateOf(false)
    val foldersFirst = mutableStateOf(true)
    val grid = mutableStateOf(false)
    val favorites = mutableStateOf(listOf<String>())

    fun init(context: Context) {
        sp = context.getSharedPreferences("eternal_pose", Context.MODE_PRIVATE)
        theme.value = sp.getInt("theme", 0)
        showHidden.value = sp.getBoolean("show_hidden", false)
        folderSizes.value = sp.getBoolean("folder_sizes", false)
        explanations.value = sp.getBoolean("explanations", true)
        confirmDelete.value = sp.getBoolean("confirm_delete", true)
        useTrash.value = sp.getBoolean("use_trash", true)
        trashDays.value = sp.getInt("trash_days", 30)
        shizuku.value = sp.getBoolean("shizuku", true)
        sort.value = sp.getInt("sort", 0)
        sortDesc.value = sp.getBoolean("sort_desc", false)
        foldersFirst.value = sp.getBoolean("folders_first", true)
        grid.value = sp.getBoolean("grid", false)
        favorites.value = readList("favorites")
    }

    fun setInt(key: String, v: Int) { sp.edit().putInt(key, v).apply() }
    fun setBool(key: String, v: Boolean) { sp.edit().putBoolean(key, v).apply() }
    fun getInt(key: String, def: Int) = sp.getInt(key, def)
    fun getBool(key: String, def: Boolean) = sp.getBoolean(key, def)
    fun getString(key: String, def: String): String = sp.getString(key, def) ?: def
    fun setString(key: String, v: String) { sp.edit().putString(key, v).apply() }
    fun getLong(key: String, def: Long) = sp.getLong(key, def)
    fun setLong(key: String, v: Long) { sp.edit().putLong(key, v).apply() }

    fun update(state: androidx.compose.runtime.MutableState<Boolean>, key: String, v: Boolean) {
        state.value = v; setBool(key, v)
    }
    fun updateInt(state: androidx.compose.runtime.MutableState<Int>, key: String, v: Int) {
        state.value = v; setInt(key, v)
    }

    private fun readList(key: String): List<String> = runCatching {
        val a = JSONArray(sp.getString(key, "[]"))
        List(a.length()) { a.getString(it) }
    }.getOrDefault(emptyList())

    private fun writeList(key: String, list: List<String>) {
        sp.edit().putString(key, JSONArray(list).toString()).apply()
    }

    fun toggleFavorite(path: String) {
        val l = favorites.value.toMutableList()
        if (!l.remove(path)) l.add(path)
        favorites.value = l
        writeList("favorites", l)
    }

    fun removeFavorite(path: String) {
        favorites.value = favorites.value - path
        writeList("favorites", favorites.value)
    }
}
