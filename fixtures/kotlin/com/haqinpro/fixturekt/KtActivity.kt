package com.haqinpro.fixturekt

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

/**
 * Shapes a real Kotlin activity carries: a lazy delegate, a companion object, a lambda field,
 * a data class, and null checks injected by the compiler. The injector must patch onCreate
 * without disturbing any of them.
 */
class KtActivity : Activity() {

    private val label: String by lazy { "ready" }
    private val clicks = mutableListOf<String>()
    private val render: (String) -> String = { value -> value.uppercase() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        clicks += (savedInstanceState?.getString("state") ?: label)
        TextView(this).apply {
            text = render(clicks.last())
            setOnClickListener { clicks += "tap" }
        }
    }

    fun clickCount(): Int = clicks.size

    data class Report(val label: String, val clicks: Int)

    fun report(): Report = Report(label, clicks.size)

    companion object {
        const val TAG: String = "KtActivity"
    }
}
