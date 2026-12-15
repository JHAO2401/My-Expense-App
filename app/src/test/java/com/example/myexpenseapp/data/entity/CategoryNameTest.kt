package com.example.myexpenseapp.data.entity

import org.junit.Assert.*
import org.junit.Test

class CategoryNameTest {
    private val categories=listOf(
        Category(1,null,"Bills"),Category(2,null,"Salary",type=CategoryType.INCOME),
        Category(3,7,"Hobbies"),Category(4,8,"Travel"))

    @Test fun defaultsAndCaseOrOuterSpacesCannotBeUsedAgain() {
        for(name in listOf("Bills","bills"," BILLS ","账单","帳單"))
            assertTrue(name,categoryNameExists(categories,7,name,CategoryType.EXPENSE))
        assertTrue(categoryNameExists(categories,7," HOBBIES ",CategoryType.EXPENSE))
    }

    @Test fun incomeAndExpenseNamesAreIndependentAndOtherAccountsAreExcluded() {
        assertFalse(categoryNameExists(categories,7,"Bills",CategoryType.INCOME))
        assertFalse(categoryNameExists(categories,7,"Salary",CategoryType.EXPENSE))
        assertFalse(categoryNameExists(categories,7,"Travel",CategoryType.EXPENSE))
        assertTrue(categoryNameExists(categories,8,"Travel",CategoryType.EXPENSE))
    }

    @Test fun editingKeepsItsOwnNameButCannotTakeAnotherCategoryName() {
        assertFalse(categoryNameExists(categories,7," hobbies ",CategoryType.EXPENSE,3))
        assertTrue(categoryNameExists(categories,7,"账单",CategoryType.EXPENSE,3))
        assertFalse(categoryNameExists(categories,7,"New category",CategoryType.EXPENSE,3))
        assertFalse(categoryNameExists(categories,7," ",CategoryType.EXPENSE))
    }

    @Test fun checkingExistingDuplicatesDoesNotMergeOrRewriteThem() {
        val legacy=categories+Category(5,7,"Bills")
        assertTrue(categoryNameExists(legacy,7,"Bills",CategoryType.EXPENSE))
        assertEquals(5,legacy.size)
        assertEquals(listOf(1L,5L),legacy.filter {it.name=="Bills"}.map {it.id})
    }
}
