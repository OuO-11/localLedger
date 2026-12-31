package com.localledger.app.domain.usecase

import com.localledger.app.domain.model.Category
import com.localledger.app.domain.model.CategoryDraft
import com.localledger.app.domain.model.CategoryError
import com.localledger.app.domain.model.ValidationError
import com.localledger.app.domain.repository.CategoryRepository

class UpsertCategoryUseCase(
    private val categoryRepo: CategoryRepository,
) {
    suspend operator fun invoke(draft: CategoryDraft): Result<Long> = resultOf {
        val name = draft.name.trim()
        if (name.isEmpty()) {
            throw ValidationError.BlankName()
        }

        val existingByName = categoryRepo.findCategory(draft.txType, name)
        if (existingByName != null && existingByName.id != draft.id) {
            throw CategoryError.DuplicateCategory(draft.txType, name)
        }

        val id = draft.id
        val category = Category(
            id = id ?: 0L,
            txType = draft.txType,
            name = name,
            sortOrder = draft.sortOrder,
        )

        if (id != null) {
            categoryRepo.getCategory(id) ?: throw ValidationError.NotFound(id)
            categoryRepo.updateCategory(category)
            id
        } else {
            categoryRepo.insertCategory(category)
        }
    }
}
