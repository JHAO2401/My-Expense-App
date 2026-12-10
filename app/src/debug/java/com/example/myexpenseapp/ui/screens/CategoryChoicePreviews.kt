package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.Category
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme

@Preview(widthDp=360,heightDp=400,showBackground=true)
@Preview(widthDp=320,heightDp=560,fontScale=1.6f,showBackground=true)
@Composable
internal fun AlignedCategoryPreview() {
    val categories=listOf(Category(1,0,"Bills",icon="receipt"),Category(2,0,"Food & Dining",icon="restaurant"),
        Category(3,0,"Lifestyle",icon="spa"),Category(4,0,"Shopping",icon="shopping_bag"),
        Category(5,0,"Transport",icon="directions_car"))
    MyExpenseAppTheme(darkTheme=true) {Surface {
        Column(Modifier.fillMaxSize().padding(20.dp)) {
            TransactionCategoryPicker(categories,categories[2],initiallyExpanded=true) {}
        }
    }}
}
