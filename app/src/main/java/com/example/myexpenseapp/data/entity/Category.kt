package com.example.myexpenseapp.data.entity

import kotlinx.serialization.Serializable

@Serializable
enum class CategoryType { INCOME, EXPENSE }

@Serializable
data class Category(
    val id: Long = 0,
    val userId: Long? = null,
    val name: String,
    val type: CategoryType = CategoryType.EXPENSE,
    val icon: String = "wallet",
    val color: String = "#6200EE"
)
