package com.example.myexpenseapp.data.entity

/** Get the category name in the selected language. */
fun localizedCategoryName(name:String,language:String):String {
    val pair=when(name.trim().lowercase()) {
        "bills","账单","帳單" -> "Bills" to "账单"
        "food & dining","餐饮","餐飲" -> "Food & Dining" to "餐饮"
        "lifestyle","生活" -> "Lifestyle" to "生活"
        "shopping","购物","購物" -> "Shopping" to "购物"
        "transport","交通" -> "Transport" to "交通"
        "allowance","零用钱","零用錢" -> "Allowance" to "零用钱"
        "other income","其他收入" -> "Other Income" to "其他收入"
        "salary","薪水" -> "Salary" to "薪水"
        "other","其他" -> "Other" to "其他"
        else -> return name
    }
    return if(language=="zh")pair.second else pair.first
}
/** Get the label for a language option. */
fun languageOptionName(code:String,language:String):String=when(code) {
    "zh" -> if(language=="zh")"中文" else "Chinese"
    else -> if(language=="zh")"英文" else "English"
}
