package com.example.myexpenseapp.data.entity

/** Match the displayed default-category name across English and Chinese. */
internal fun categoryNameKey(name: String): String =
    localizedCategoryName(name.trim(),"en").lowercase(java.util.Locale.ROOT)

/** Check for an existing category with this name. */
internal fun categoryNameExists(categories: List<Category>,userId: Long,name: String,type: CategoryType,exceptId: Long? = null): Boolean {
    val key=categoryNameKey(name)
    return key.isNotEmpty() && categories.any {
        (it.userId==null || it.userId==userId) && it.type==type && it.id!=exceptId && categoryNameKey(it.name)==key
    }
}
