package com.haqinpro.core.error

class EngineException(
    val code: ErrorCode,
    val detail: String? = null,
    cause: Throwable? = null,
) : Exception("[${code.code}] ${code.name}: ${detail ?: ""}", cause) {

    val info: ErrorInfo get() = ErrorCatalog.of(code, detail)

    companion object {
        fun wrap(code: ErrorCode, throwable: Throwable, detail: String? = null): EngineException =
            if (throwable is EngineException) throwable
            else EngineException(code, detail ?: throwable.message, throwable)
    }
}
