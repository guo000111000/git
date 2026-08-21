package com.java.myapplication

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.RadioButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.text.DecimalFormat

class MainActivity : AppCompatActivity() {

    private val moneyFormat = DecimalFormat("#,##0.00")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val principalInput = findViewById<EditText>(R.id.input_principal)
        val winRateInput = findViewById<EditText>(R.id.input_winrate)
        val oddsInput = findViewById<EditText>(R.id.input_odds)
        val netRadio = findViewById<RadioButton>(R.id.radio_net)
        val calcButton = findViewById<Button>(R.id.btn_calculate)

        val riskCard = findViewById<TextView>(R.id.risk_card)
        val riskDesc = findViewById<TextView>(R.id.risk_desc)
        val resultPanel = findViewById<View>(R.id.result_panel)
        val resultRows = findViewById<android.widget.LinearLayout>(R.id.result_rows)

        calcButton.setOnClickListener {
            val principal = principalInput.text.toString().toDoubleOrNull()
            val winRatePct = winRateInput.text.toString().toDoubleOrNull()
            val odds = oddsInput.text.toString().toDoubleOrNull()

            when {
                principal == null || principal <= 0 -> toast("请输入大于 0 的本金")
                winRatePct == null || winRatePct <= 0 || winRatePct >= 100 ->
                    toast("胜率需在 0 到 100 之间（不含端点）")
                odds == null || odds <= 0 -> toast("请输入大于 0 的赔率")
                else -> {
                    val oddsType = if (netRadio.isChecked) OddsType.NET else OddsType.GROSS
                    val winRate = winRatePct / 100.0
                    val result = try {
                        KellyCalculator.calculate(principal, winRate, odds, oddsType)
                    } catch (e: Exception) {
                        toast(e.message ?: "计算错误")
                        return@setOnClickListener
                    }

                    // 风险等级卡片
                    val (bgColor, textColor) = when (result.riskLevel) {
                        RiskLevel.NO_BET -> 0xFFFDE7E9.toInt() to 0xFFB71C1C.toInt()
                        RiskLevel.LOW -> 0xFFE3F2FD.toInt() to 0xFF1565C0.toInt()
                        RiskLevel.MEDIUM -> 0xFFE8F5E9.toInt() to 0xFF2E7D32.toInt()
                        RiskLevel.HIGH -> 0xFFFFF3E0.toInt() to 0xFFE65100.toInt()
                        RiskLevel.EXTREME -> 0xFFFDE7E9.toInt() to 0xFFB71C1C.toInt()
                    }
                    riskCard.setBackgroundColor(bgColor)
                    riskCard.setTextColor(textColor)
                    riskCard.text = "风险等级：${result.riskLevel.label()}"
                    riskDesc.text = result.riskLevelDesc

                    // 结果行
                    resultRows.removeAllViews()
                    addResultRow(resultRows, "凯利比例", KellyCalculator.toPercent(result.kellyFraction), true)
                    addResultRow(resultRows, "建议投入金额", "${moneyFormat.format(result.recommendAmount)} 元", true)
                    addResultRow(resultRows, "保守方案（半凯利）", "${moneyFormat.format(result.conservativeAmount)} 元", false)
                    addResultRow(resultRows, "激进方案（3/4 凯利）", "${moneyFormat.format(result.aggressiveAmount)} 元", false)
                    val edgeStr = if (result.edgeAmount > 0)
                        "+${moneyFormat.format(result.edgeAmount)} 元"
                    else
                        moneyFormat.format(result.edgeAmount) + " 元"
                    addResultRow(resultRows, "期望收益（每投 1 元）", edgeStr, false)

                    resultPanel.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun addResultRow(
        container: android.widget.LinearLayout,
        label: String,
        value: String,
        emphasis: Boolean
    ) {
        val tv = TextView(this)
        tv.text = "$label\n$value"
        tv.textSize = if (emphasis) 20f else 15f
        tv.setPadding(0, 8, 0, 8)
        tv.setTextColor(0xFF1A1A1A.toInt())
        container.addView(tv)
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }
}
