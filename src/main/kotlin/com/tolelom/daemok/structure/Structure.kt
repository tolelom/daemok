package com.tolelom.daemok.structure

import com.google.gson.Gson

data class GoPackage(
    val importPath: String,
    val dir: String,
    val name: String,
    val files: Int,
)

data class Dependency(
    val from: String,
    val to: String,
)

data class Implementation(
    val from: String,
    val to: String,
)

data class Structure(
    val project: String,
    val packages: List<GoPackage>,
    val dependencies: List<Dependency>,
    val implementations: List<Implementation>,
    val indexing: Boolean,
)

fun Structure.toJson(): String = Gson().toJson(this)
