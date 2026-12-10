package com.example.calcnotif

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale

class MainActivity : Activity() {
    private var expr = ""
    private var justEvaluated = false
    private lateinit var display: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#14141F"))
            setPadding(20, 40, 20, 20)
        }
        display = TextView(this).apply {
            text = "0"; setTextColor(Color.WHITE)
            gravity = Gravity.END or Gravity.BOTTOM
            setPadding(16, 16, 16, 24); isSingleLine = true
            setAutoSizeTextTypeUniformWithConfiguration(14, 48, 2, TypedValue.COMPLEX_UNIT_SP)
            setOnLongClickListener {
                startActivity(Intent(this@MainActivity, ConfigActivity::class.java)); true
            }
        }
        root.addView(display, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val grid = GridLayout(this).apply { columnCount = 4; rowCount = 5 }
        val keys = listOf("C","⌫","(",")","7","8","9","÷","4","5","6","×","1","2","3","−","0",".","=","+")
        for (k in keys) {
            val b = Button(this).apply {
                text = k; textSize = 22f; setTextColor(Color.WHITE); stateListAnimator = null
                background = rounded(when(k){ "=" -> "#4F7CFF"; "+","−","×","÷" -> "#33334A"; "C" -> "#55303A"; else -> "#232334" })
                setOnClickListener { onKey(k) }
            }
            val lp = GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED, 1f),
                GridLayout.spec(GridLayout.UNDEFINED, 1f)
            ).apply { width = 0; height = 0; setMargins(6,6,6,6) }
            grid.addView(b, lp)
        }
        root.addView(grid, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 2f))
        setContentView(root)
    }

    private fun rounded(hex: String) = GradientDrawable().apply {
        cornerRadius = 28f; setColor(Color.parseColor(hex))
    }

    private fun onKey(k: String) {
        when (k) {
            "C" -> { expr = ""; justEvaluated = false; show() }
            "⌫" -> {
                if (justEvaluated) { expr = ""; justEvaluated = false }
                else if (expr.isNotEmpty()) expr = expr.dropLast(1)
                show()
            }
            "=" -> {
                if (expr.isEmpty()) return
                try { expr = Calc.fmt(Calc.eval(expr)); justEvaluated = true }
                catch (e: Exception) { display.text = "خطأ"; expr = ""; justEvaluated = true; return }
                show()
            }
            else -> {
                if (justEvaluated) { if (k[0].isDigit() || k == "." || k == "(") expr = ""; justEvaluated = false }
                if (expr.length > 40) return
                expr += k; show()
            }
        }
    }
    private fun show() { display.text = if (expr.isEmpty()) "0" else expr }
}

object Calc {
    fun eval(expr: String): Double {
        val s = expr.replace("×","*").replace("÷","/").replace("−","-").replace(" ","")
        val p = Parser(s); val v = p.expr()
        if (p.i < s.length) throw IllegalArgumentException(); return v
    }
    fun fmt(d: Double): String {
        if (d.isNaN() || d.isInfinite()) return "خطأ"
        if (d == Math.floor(d) && Math.abs(d) < 1e15) return d.toLong().toString()
        return String.format(Locale.US, "%.10f", d).trimEnd('0').trimEnd('.')
    }
    private class Parser(val s: String) {
        var i = 0
        fun expr(): Double { var v = term(); while (i < s.length && (s[i]=='+'||s[i]=='-')) { val op = s[i++]; val r = term(); v = if(op=='+') v+r else v-r }; return v }
        fun term(): Double { var v = factor(); while (i < s.length && (s[i]=='*'||s[i]=='/')) { val op = s[i++]; val r = factor(); v = if(op=='*') v*r else v/r }; return v }
        fun factor(): Double {
            if (i < s.length && s[i]=='-') { i++; return -factor() }
            if (i < s.length && s[i]=='+') { i++; return factor() }
            if (i < s.length && s[i]=='(') { i++; val v = expr(); if (i>=s.length || s[i]!=')') throw IllegalArgumentException(); i++; return v }
            val start = i; while (i < s.length && (s[i].isDigit() || s[i]=='.')) i++
            if (start == i) throw IllegalArgumentException(); return s.substring(start, i).toDouble()
        }
    }
}
