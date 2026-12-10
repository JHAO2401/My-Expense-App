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

/** Match the displayed default-category name across English and Chinese. */
internal fun categoryNameKey(name: String): String =
    localizedCategoryName(name.trim(),"en").lowercase(java.util.Locale.ROOT)

internal fun categoryNameExists(categories: List<Category>,userId: Long,name: String,type: CategoryType,exceptId: Long? = null): Boolean {
    val key=categoryNameKey(name)
    return key.isNotEmpty() && categories.any {
        (it.userId==null || it.userId==userId) && it.type==type && it.id!=exceptId && categoryNameKey(it.name)==key
    }
}
