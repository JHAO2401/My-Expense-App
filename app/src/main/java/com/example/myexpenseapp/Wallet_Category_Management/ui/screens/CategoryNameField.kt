package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.Category
import com.example.myexpenseapp.data.entity.CategoryType
import com.example.myexpenseapp.data.entity.categoryNameExists
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.components.OutlinedTextField

/** Explain that this category name is already used. */
internal fun categoryNameTakenMessage(): String =
    tr("A category with this name already exists for this type. Choose another name.","该类型已存在同名分类，请换一个名称。")

/** Show the input for a category name. */
@Composable
internal fun CategoryNameField(value: String,onValueChange: (String)->Unit,categories: List<Category>,
    userId: Long,type: CategoryType,editingId: Long? = null,enabled: Boolean = true) {
    val duplicate=categoryNameExists(categories,userId,value,type,editingId)
    OutlinedTextField(value=value,onValueChange=onValueChange,
        label={Text(tr("Category name","分类名称"))},
        leadingIcon={ExpenseIcon(ExpenseIcon.Category,Modifier.size(22.dp))},
        isError=duplicate,
        supportingText=if(duplicate)({Text(categoryNameTakenMessage(),Modifier.testTag("category-name-error"))}) else null,
        singleLine=true,enabled=enabled,modifier=Modifier.fillMaxWidth().testTag("category-name"))
}
