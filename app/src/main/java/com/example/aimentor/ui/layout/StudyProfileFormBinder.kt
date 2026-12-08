package com.example.aimentor.ui.layout

import android.content.Context
import android.view.View
import com.example.aimentor.R
import com.example.aimentor.data.model.EducationLevel
import com.example.aimentor.data.model.ExplanationStyle
import com.example.aimentor.data.model.StudySubject
import com.example.aimentor.databinding.LayoutFormHoSoHocTapBinding
import com.example.aimentor.viewmodel.OnboardingUiState
import com.google.android.material.chip.Chip

/**
 * Gắn dữ liệu [OnboardingUiState] vào layout dùng chung `layout_form_ho_so_hoc_tap.xml`
 * cho cả màn hình Thiết lập ban đầu và hộp thoại Chỉnh sửa hồ sơ trong Cài đặt.
 */
object StudyProfileFormBinder {

    fun bind(
        context: Context,
        binding: LayoutFormHoSoHocTapBinding,
        uiState: OnboardingUiState,
        onSelectEducationLevel: (EducationLevel) -> Unit,
        onToggleSubject: (StudySubject) -> Unit,
        onSelectExplanationStyle: (ExplanationStyle) -> Unit
    ) {
        binding.chipGroupLevel.removeAllViews()
        EducationLevel.entries.forEach { level ->
            val chip = createFilterChip(
                context = context,
                text = educationLevelLabel(context, level),
                checked = uiState.educationLevel == level
            ) {
                onSelectEducationLevel(level)
            }
            binding.chipGroupLevel.addView(chip)
        }

        binding.chipGroupSubjects.removeAllViews()
        val displayedSubjects = (StudySubject.forEducationLevel(uiState.educationLevel) +
            uiState.selectedSubjects).distinct()
        displayedSubjects.forEach { subject ->
            val chip = createFilterChip(
                context = context,
                text = studySubjectLabel(context, subject),
                checked = uiState.selectedSubjects.contains(subject)
            ) {
                onToggleSubject(subject)
            }
            binding.chipGroupSubjects.addView(chip)
        }

        if (uiState.errorMessage != null) {
            binding.tvProfileFormError.visibility = View.VISIBLE
            binding.tvProfileFormError.text = uiState.errorMessage
        } else {
            binding.tvProfileFormError.visibility = View.GONE
        }

        binding.chipGroupStyle.removeAllViews()
        ExplanationStyle.entries.forEach { style ->
            val chip = createFilterChip(
                context = context,
                text = explanationStyleLabel(context, style),
                checked = uiState.explanationStyle == style
            ) {
                onSelectExplanationStyle(style)
            }
            binding.chipGroupStyle.addView(chip)
        }
    }

    private fun createFilterChip(
        context: Context,
        text: String,
        checked: Boolean,
        onClick: () -> Unit
    ): Chip {
        return Chip(context).apply {
            this.text = text
            isCheckable = true
            isChecked = checked
            setOnClickListener { onClick() }
        }
    }
}

fun educationLevelLabel(context: Context, level: EducationLevel): String {
    return when (level) {
        EducationLevel.MIDDLE_SCHOOL -> context.getString(R.string.level_middle_school)
        EducationLevel.HIGH_SCHOOL -> context.getString(R.string.level_high_school)
        EducationLevel.UNIVERSITY -> context.getString(R.string.level_university)
    }
}

fun studySubjectLabel(context: Context, subject: StudySubject): String {
    return when (subject) {
        StudySubject.MATH -> context.getString(R.string.subject_math)
        StudySubject.SCIENCE -> context.getString(R.string.subject_science)
        StudySubject.PHYSICS -> context.getString(R.string.subject_physics)
        StudySubject.CHEMISTRY -> context.getString(R.string.subject_chemistry)
        StudySubject.BIOLOGY -> context.getString(R.string.subject_biology)
        StudySubject.LITERATURE -> context.getString(R.string.subject_literature)
        StudySubject.ENGLISH -> context.getString(R.string.subject_english)
        StudySubject.PROGRAMMING -> context.getString(R.string.subject_programming)
        StudySubject.HISTORY -> context.getString(R.string.subject_history)
        StudySubject.GEOGRAPHY -> context.getString(R.string.subject_geography)
        StudySubject.CIVICS -> context.getString(R.string.subject_civics)
        StudySubject.ECONOMICS -> context.getString(R.string.subject_economics)
        StudySubject.ENGINEERING -> context.getString(R.string.subject_engineering)
        StudySubject.LANGUAGE -> context.getString(R.string.subject_language)
    }
}

fun explanationStyleLabel(context: Context, style: ExplanationStyle): String {
    return when (style) {
        ExplanationStyle.CONCISE -> context.getString(R.string.style_concise)
        ExplanationStyle.DETAILED -> context.getString(R.string.style_detailed)
        ExplanationStyle.STEP_BY_STEP -> context.getString(R.string.style_step_by_step)
    }
}
