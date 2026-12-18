package com.mandor.app.domain.employee

object EmployeeCodeGenerator {
    private const val PREFIX = "PKJ-"
    private val CODE_REGEX = Regex("^PKJ-(\\d+)$")

    fun nextCode(existingCodes: Collection<String>): String {
        val maxNumber = existingCodes
            .mapNotNull { code ->
                CODE_REGEX.matchEntire(code.trim().uppercase())
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.toIntOrNull()
            }
            .maxOrNull() ?: 0

        var candidateNumber = maxNumber + 1
        val normalizedExisting = existingCodes.map { it.trim().uppercase() }.toSet()
        while (true) {
            val candidate = "$PREFIX${candidateNumber.toString().padStart(3, '0')}"
            if (candidate !in normalizedExisting) {
                return candidate
            }
            candidateNumber++
        }
    }
}
