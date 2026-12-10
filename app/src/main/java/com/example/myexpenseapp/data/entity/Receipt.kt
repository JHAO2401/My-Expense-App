package com.example.myexpenseapp.data.entity

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.util.Locale
import kotlinx.serialization.Serializable

@Serializable
internal enum class ReceiptAdjustmentUnit { AMOUNT, PERCENT }

@Serializable
internal data class ReceiptLineItem(
    val name: String,
    val quantity: String = "1",
    val amount: String = "",
    val unitPrice: String? = null,
    val itemCode: String? = null
)

@Serializable
internal data class ReceiptCharge(val name: String, val amount: String, val unit: ReceiptAdjustmentUnit = ReceiptAdjustmentUnit.AMOUNT)

internal data class RecognizedReceipt(
    val merchant: String? = null,
    val date: LocalDate? = null,
    val time: LocalTime? = null,
    val category: String? = null,
    val total: String? = null,
    val currency: String? = null,
    val tax: String? = null,
    val paymentMethod: String? = null,
    val walletHint: String? = null,
    val receiptNumber: String? = null,
    val subtotal: String? = null,
    val taxUnit: ReceiptAdjustmentUnit = ReceiptAdjustmentUnit.AMOUNT,
    val discount: String? = null,
    val discountUnit: ReceiptAdjustmentUnit = ReceiptAdjustmentUnit.AMOUNT,
    val items: List<ReceiptLineItem> = emptyList(),
    val taxRate: String? = null,
    val charges: List<ReceiptCharge> = emptyList()
)

internal fun receiptMoney(value: String): BigDecimal? {
    val text = value.trim().replace(" ", "")
    if (text.length > 32 || !Regex("""-?\d[\d.,]*""").matches(text)) return null
    val separator = maxOf(text.lastIndexOf('.'), text.lastIndexOf(','))
    val normalized = when {
        separator < 0 -> text
        text.length - separator - 1 in 1..2 ->
            text.take(separator).replace(",", "").replace(".", "") + "." + text.drop(separator + 1)
        else -> text.replace(",", "")
    }
    return normalized.toBigDecimalOrNull()
}

internal fun BigDecimal.receiptAmount(): String = setScale(2, RoundingMode.HALF_UP).toPlainString()

internal fun receiptWebLink(value: String): String? {
    val text = value.trim()
    if (text.any(Char::isWhitespace)) return null
    val candidate = when {
        text.startsWith("https://", true) || text.startsWith("http://", true) -> text
        Regex("""^(?:[a-z0-9-]+\.)+[a-z]{2,}(?::[0-9]+)?(?:[/#?].*)?$""", RegexOption.IGNORE_CASE).matches(text) -> "https://$text"
        else -> return null
    }
    return runCatching { java.net.URI(candidate) }.getOrNull()
        ?.takeIf { it.scheme.lowercase(Locale.ROOT) in setOf("http", "https") && !it.host.isNullOrBlank() && it.userInfo == null }
        ?.toASCIIString()
}

internal object ReceiptParser {
    private val usPostal = Regex("""\b(?:AL|AK|AZ|AR|CA|CO|CT|DE|DC|FL|GA|HI|ID|IL|IN|IA|KS|KY|LA|ME|MD|MA|MI|MN|MS|MO|MT|NE|NV|NH|NJ|NM|NY|NC|ND|OH|OK|OR|PA|RI|SC|SD|TN|TX|UT|VT|VA|WA|WV|WI|WY)\s+\d{5}(?:-\d{4})?\b""", RegexOption.IGNORE_CASE)
    private val currencies = mapOf(
        "MYR" to "MYR", "RM" to "MYR", "USD" to "USD", "US$" to "USD", "SGD" to "SGD",
        "S$" to "SGD", "EUR" to "EUR", "€" to "EUR", "GBP" to "GBP", "£" to "GBP",
        "JPY" to "JPY", "CNY" to "CNY", "RMB" to "CNY", "IDR" to "IDR", "RP" to "IDR",
        "AUD" to "AUD", "A$" to "AUD", "THB" to "THB", "฿" to "THB"
    )
    private val currencyPattern = Regex(
        "(?<![A-Z])(" + currencies.keys.joinToString("|") { Regex.escape(it) } + ")(?![A-Z])",
        RegexOption.IGNORE_CASE
    )
    private val decimal = Regex("""(?<![\d.,/%-])(?:\d{1,3}(?:[,. ]\d{3})+|\d+)[.,][ \t]*\d{1,2}(?![\d.,/%])""")
    private val percent = Regex("""(\d{1,2}(?:[.,]\d{1,2})?)\s*%""")
    private val totalLabels = listOf(
        Regex("""\b(grand\s*total|net\s*(?:total|amount)|total\s*(?:due|payable|paid|amount|incl\w*)|amount\s*(?:due|payable|paid)|balance\s*due|jumlah\s+(?:bayar(?:an)?|keseluruhan|besar|akhir)|(?:jumlah|amaun)\s+(?:yang\s+)?(?:perlu|mesti)\s+dibayar)\b|^\s*(?:应付|應付|实付|實付|總計|总计|合计|合計|總金額|总金额)""", RegexOption.IGNORE_CASE),
        Regex("""^\s*(?:total\b|jumlah\b)""", RegexOption.IGNORE_CASE)
    )
    private val excludedTotal = Regex(
        """^\s*(?:(?:grand\s+)?total\s+(?:items?|units?|qty|tax|sst|gst|vat|discount|savings?|change|rounding|tender|before|excl\w*)\b|sub\s*total\b|jumlah\s+(?:barang|item|kuantiti|cukai|diskaun|potongan|kecil|sebelum|tanpa)\b|小\s*[计計]|折扣|找[零續续]|合[计計]\s*(?:件数|件數|数量|數量|税额|稅額))""",
        RegexOption.IGNORE_CASE
    )
    private val subtotalLabel = Regex("""\b(?:sub\s*total|total\s+excl\w*|total\s+before|amount\s+before|jumlah\s+(?:kecil|sebelum\s+cukai|tanpa\s+cukai)|subjumlah)\b|小\s*[计計]""", RegexOption.IGNORE_CASE)
    private val damagedSubtotal = Regex(
        """^sub\s*t[o0](?:t[a4][l1i]?|[a4][l1i]?|t[l1i]|t[l1i][a4]|[l1i][a4])(?=\s*(?::|\p{Sc}|[A-Z]{2,3}\s*\d|\d|$))""",
        RegexOption.IGNORE_CASE
    )

    private val taxableBase = Regex("""^\s*taxable\s+(?:amt\b|amount\b|sales\b|total\b)""", RegexOption.IGNORE_CASE)
    private val itemCountLabel = Regex("""^\s*\d+\s+(?:no\.?|items?|pcs\.?)\s*$""", RegexOption.IGNORE_CASE)
    private val roundingLabel = Regex("""^\s*(?:rounding\b|pembundaran\b)""", RegexOption.IGNORE_CASE)
    private val changeLabel = Regex("""^\s*(?:(?:change|cash\s+change|baki)\b|找[零續续])""", RegexOption.IGNORE_CASE)
    private val cashTenderLabel = Regex("""^\s*(?:(?:cash|tunai)\b|現金|现金)""", RegexOption.IGNORE_CASE)
    private val repeatedDenomination = Regex("""^\s*([A-Z]{2,3})\s*(\d+)\s+\1\s*(\d+[.,]\s*\d{1,2})\s*$""", RegexOption.IGNORE_CASE)

    private fun isSubtotal(line: String): Boolean = subtotalLabel.containsMatchIn(line) || damagedSubtotal.containsMatchIn(line.trim())

    fun isSummaryItemName(name: String): Boolean = isSubtotal(name) || taxableBase.containsMatchIn(name) ||
        itemCountLabel.matches(name) || totalLabels.any { it.matches(name.trim()) }
    private val taxLabel = Regex("""\b(?:sst|gst|vat|sales\s*tax|service\s*tax|tax|cukai(?:\s+(?:perkhidmatan|jualan))?)\b|税额|稅額|税金|稅金""", RegexOption.IGNORE_CASE)
    private val nonTaxAmount = Regex(
        """\b(?:no|number|id|registration|invoice|reg|incl\w*|excl\w*|exempt|taxable|before|after|subject|summary|supplies|sebelum|tanpa|nombor|pendaftaran)\b""",
        RegexOption.IGNORE_CASE
    )
    private val discountLabel = Regex("""\b(?:discount|coupon|voucher|rebate|diskaun|potongan)\b|\bf\.?\s*o\.?\s*c\b|折扣|优惠|折讓|折让|優惠""", RegexOption.IGNORE_CASE)
    private val signedAmountDigits = """(?:\d{1,3}(?:[,. ]\d{3})+|\d+)[.,]\s*\d{1,2}"""
    private val trailingSignedAmount = Regex("""(?:[-−]\s*\p{Sc}?\s*($signedAmountDigits)|($signedAmountDigits)\s*[-−])\s*$""")
    private val itemCodeLabel = Regex("""\b(?:sku|plu|ean|upc|barcode|item\s+(?:code|no\.?))\s*[:#=]?\s*([A-Z0-9][A-Z0-9_-]{1,31})\b""", RegexOption.IGNORE_CASE)
    private val itemCodeToken = Regex("""[A-Z0-9]+(?:[-_][A-Z0-9]+)*""", RegexOption.IGNORE_CASE)
    private val leadingItemCode = Regex("""^([A-Z0-9][A-Z0-9_-]{3,31})\s+""", RegexOption.IGNORE_CASE)
    private val productSize = Regex("""\d+(?:G|MG|KG|L|ML|CL|OZ|LB|PC|PCS|PK|CT|CM|MM|M|TB|GB|MB|PACK)|\d+[-_]?IN[-_]?\d+""", RegexOption.IGNORE_CASE)
    private val itemHeading = Regex(
        """^(?:(?:order\s+items?|items?(?:\s+(?:name|description))?|description|qty\s+(?:item|description)|""" +
            """(?:nama|senarai)\s+(?:barang|item)|butiran(?:\s+barang)?|keterangan|barang|kuantiti\s+(?:barang|item))""" +
            """(?:\s*[:|]|\s+(?:qty|quantity|unit|price|amount|total|kuantiti|harga|seunit|amaun|jumlah|[#$]))*|""" +
            """(?:(?:數量|数量)\s*)?(?:商品(?:[名各][稱称]|明細|明细)?|品名|品項|品项|項目|项目)""" +
            """(?:[\s|:：]*(?:品名|數量|数量|單價|单价|金額|金额|小計|小计))*\s*[:：]?)\s*$""",
        RegexOption.IGNORE_CASE
    )
    private val metadata = Regex(
        """\b(?:sub\s*total|total|amount\s+due|balance|cash|change|tender|tax|sst|gst|vat|discount|saving|rounding|receipt|invoice|resit|date|time|cashier|table|pax|tel|phone|registration|thank|visa|mastercard|payment|qty|quantity|description|unit\s+price|invois|tarikh|masa|cukai|tunai|baki|diskaun|potongan|juruwang|bayaran|pembayaran|kuantiti|harga\s+seunit)\b|^\s*(?:總計|总计|合計|合计|小計|小计|稅額|税额|折扣|實付|实付|應付|应付|現金|现金|找零|統一編號|发票号|發票號|單號|单号|日期|時間|时间)""",
        RegexOption.IGNORE_CASE
    )
    private val webNoise = Regex(
        """tripadvi\w*|edit\s*(?:i?mage|photo)|google|google\s*lens|pinterest|related\s*images|visit\s*(?:site|website)?|share\s*image|search\s*(?:image|inside)|indete\w*|image\s*(?:result|search)|view\s*(?:image|original)""",
        RegexOption.IGNORE_CASE
    )
    private val headerNoise = Regex(
        """^(?:tax\s+invoice|invoice|official\s+receipt|sales\s+receipt|receipt|resit|welcome|thank\s+you|cashier|date\b|time\b|tel\b|phone\b|fax\b|tax\b|sst\b|gst\b|www\.|https?://|level\b|lot\b|unit\b|jalan\b|address\b|invois\b|tarikh\b|masa\b|terima\s+kasih\b|juruwang\b|收據|收据|發票|发票|購物明細|购物明细|歡迎光臨|欢迎光临|謝謝|谢谢)|\b(?:road|street|lorong|postcode)\b|@""",
        RegexOption.IGNORE_CASE
    )
    private val numberDate = Regex("""(?<!\d)(\d{1,4})\s*[/.-]\s*(\d{1,2})\s*[/.-]\s*(\d{1,4})(?!\d)""")
    private val cjkDate = Regex("""(?<!\d)(\d{4})\s*年\s*(\d{1,2})\s*月\s*(\d{1,2})\s*日""")
    private val writtenDate = Regex(
        """\b(\d{1,2})[\s/-]+(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)[\s/-]+(\d{4}|\d{2})\b""",
        RegexOption.IGNORE_CASE
    )
    private val clock = Regex("""(?<!\d)(?<!\d:)(\d{1,2}):(\d{2})(?::(\d{2}))?(?![\d:])\s*(AM|PM)?""", RegexOption.IGNORE_CASE)
    private val dateLabel = Regex("""\b(?:date|tarikh)\b|日期""", RegexOption.IGNORE_CASE)
    private val timeLabel = Regex("""\b(?:time|masa)\b|时间|時間""", RegexOption.IGNORE_CASE)
    private val receiptNumber = Regex(
        """\b(?:receipt|invoice|bill|transaction|resit|invois)\s*(?:no\b\.?|number\b|id\b|#)\s*[:#-]?\s*([A-Z0-9][A-Z0-9/-]{2,63})\b""",
        RegexOption.IGNORE_CASE
    )
    private val payments = listOf(
        "Debit Card" to Regex("""\b(?:debit(?:\s*card)?|mydebit)\b|借记卡|扣账卡""", RegexOption.IGNORE_CASE),
        "Credit Card" to Regex("""\bcredit(?:\s*card)?\b|信用卡""", RegexOption.IGNORE_CASE),
        "E-wallet" to Regex("""\b(?:e[ -]?wallet|tng|touch\s*'?n\s*go|grabpay|boost|shopeepay)\b""", RegexOption.IGNORE_CASE),
        "Bank Transfer" to Regex("""\b(?:bank\s+transfer|duit\s*now|fpx)\b|转账""", RegexOption.IGNORE_CASE),
        "Card" to Regex("""\b(?:visa|mastercard|amex|card\s+payment)\b""", RegexOption.IGNORE_CASE),
        "Cash" to Regex("""^\s*(?:cash|tunai|现金)(?:\s*[:\d]|\s*$)|\bpayment(?:\s+method)?\s*[:=-]?\s*cash\b""", RegexOption.IGNORE_CASE)
    )
    private val banks = mapOf(
        "maybank" to "Maybank", "cimb" to "CIMB", "public bank" to "Public Bank",
        "hong leong" to "Hong Leong", "rhb" to "RHB", "ambank" to "AmBank",
        "bank islam" to "Bank Islam", "uob" to "UOB", "ocbc" to "OCBC", "hsbc" to "HSBC"
    )


    private val feeHeading = Regex(
        """^(?:(?:\d+[.)]|\d+\s*[xX×]?)\s+)?(delivery(?:\s+(?:fee|charge|cost))?|shipping(?:\s+(?:fee|charge|cost))?|(?:service|serv\.?)\s+(?:fee|charge)|(?:processing|convenience|platform|booking|handling|packaging|packing)\s*(?:fee|charge)?|tip|gratuity|rounding(?:\s+adjustment)?|caj\s+(?:perkhidmatan|penghantaran|pembungkusan)|fi\s+penghantaran|kos\s+penghantaran|pembundaran)\b|^\s*(服務費|服务费|運費|运费|配送費|配送费|包裝費|包装费)""",
        RegexOption.IGNORE_CASE
    )

    private fun feeName(line: String): String? {
        val match = feeHeading.find(line.trim()) ?: return null
        val name = match.groupValues[1].ifBlank { match.groupValues[2] }
        val tail = currencyPattern.replace(line.trim().drop(match.range.last + 1), "").trim()
        if (name.equals("delivery", true) || name.equals("shipping", true)) {
            if (tail.firstOrNull()?.let { it.isLetter() && !tail.startsWith("free", true) } == true) return null
        }
        return if (name.startsWith("serv.", ignoreCase = true)) {
            "Service " + name.substringAfter('.').trimStart()
        } else name.replaceFirstChar { it.uppercase() }
    }

    private fun parseCharges(lines: List<String>): List<ReceiptCharge> = lines.mapIndexedNotNull { index, line ->
        val label = feeName(line) ?: return@mapIndexedNotNull null
        val signedRounding = if (roundingLabel.containsMatchIn(line)) signedReduction(line)?.negate() else null
        val money = signedRounding?.receiptAmount() ?: amount(line) ?: nextAmount(lines, index)
        val rate = percent.find(line)?.groupValues?.get(1)?.replace(',', '.')
        val value = money ?: rate ?: if (Regex("""\b(?:free|foc)\b""", RegexOption.IGNORE_CASE).containsMatchIn(line)) "0.00" else return@mapIndexedNotNull null
        ReceiptCharge(label, value, if (money == null && rate != null) ReceiptAdjustmentUnit.PERCENT else ReceiptAdjustmentUnit.AMOUNT)
    }

    fun canLookForQuantity(description: String): Boolean = description.count(Char::isLetter) >= 2 &&
        !isSummaryItemName(description) && feeName(description) == null &&
        !discountLabel.containsMatchIn(description) && !metadata.containsMatchIn(description)

    fun cleanItemName(value: String): String =
        currencyPattern.replace(value, " ").replace(Regex("""[$€£¥฿]"""), " ")
            .replace(Regex("""\s+"""), " ").trim()

    private fun receiptTime(lines: List<String>): LocalTime? {
        val prioritized = lines.sortedByDescending { timeLabel.containsMatchIn(it) || dateLabel.containsMatchIn(it) || parseDate(it) != null }
        for (line in prioritized.filter { timeLabel.containsMatchIn(it) || parseDate(it) != null }) {
            parseTime(line)?.let { return it }
            val timestamp = numberDate.replace(line, " ")
            val candidate = Regex("""(?<![\w])([0-2IlOo]?[0-9IlOo])\s*[.;\s]\s*([0-5IlOo][0-9IlOo])\s*(AM|PM)?\b""", RegexOption.IGNORE_CASE).find(timestamp)
                ?: continue
            val hour = candidate.groupValues[1]
            val minute = candidate.groupValues[2]
            parseTime(hour + ":" + minute + " " + candidate.groupValues[3])?.let { return it }
        }
        return prioritized.firstNotNullOfOrNull(::parseTime)
    }

    fun parse(pages: List<String>, merchantHints: List<String> = emptyList()): RecognizedReceipt {
        val lines = mergePages(pages)
        val combined = lines.joinToString("\n")
        val usReceipt = usPostal.containsMatchIn(combined)
        val header = lines.take(20).takeWhile { parseDate(it) == null && !isSubtotal(it) }
        val merchant = header.firstOrNull { it in merchantHints && isMerchant(it) }
            ?: header.firstOrNull(::isMerchant)
        val totalMatch = totalLabels.firstNotNullOfOrNull { label ->
            lines.indices.reversed().firstNotNullOfOrNull { index ->
                val line = lines[index]
                if (!label.containsMatchIn(line) || isSubtotal(line) || excludedTotal.containsMatchIn(line)) null
                else {
                    val inlineAmount = amount(line)
                    (inlineAmount ?: nextAmount(lines, index))
                        ?.takeIf { receiptMoney(it)?.signum() == 1 }
                        ?.let { value -> value to (currency(line) ?: if (inlineAmount == null) lines.getOrNull(index + 1)?.let(::currency) else null) }
                }
            }
        }
        val subtotals = lines.indices.mapNotNull { index ->
            if (!isSubtotal(lines[index])) return@mapNotNull null
            (amount(lines[index]) ?: nextAmount(lines, index))?.let { index to it }
        }
        val paidInCash = subtotals.lastOrNull()?.let { (index, value) ->
            confirmsCashPayment(lines, index, value)
        } == true
        val roundedPayable = subtotals.lastOrNull()?.takeIf { (index, value) ->
            val (priorIndex, prior) = subtotals.getOrNull(subtotals.lastIndex - 1) ?: return@takeIf false
            val roundingIndex = (priorIndex + 1 until index).singleOrNull { roundingLabel.containsMatchIn(lines[it]) }
                ?: return@takeIf false
            val roundingLine = lines[roundingIndex]
            val rounding = signedReduction(roundingLine)?.negate()
                ?: (amount(roundingLine) ?: nextAmount(lines, roundingIndex))?.let(::receiptMoney)
                ?: return@takeIf false
            val before = receiptMoney(prior) ?: return@takeIf false
            val after = receiptMoney(value) ?: return@takeIf false
            rounding.signum() != 0 && (before + rounding).compareTo(after) == 0
        }
        val total = totalMatch?.first ?: subtotals.lastOrNull()?.second?.takeIf { paidInCash } ?: roundedPayable?.second
        val taxLines = lines.filter { taxLabel.containsMatchIn(it) && !nonTaxAmount.containsMatchIn(it) }
        val taxRate = taxLines.firstNotNullOfOrNull { percent.find(it)?.groupValues?.get(1)?.replace(',', '.') }
        val statedTax = taxLines.asReversed().firstNotNullOfOrNull(::amount)
        val totalValue = total?.let(::receiptMoney)
        val taxValue = statedTax?.let(::receiptMoney)
        val suspiciousTax = taxValue != null && totalValue != null && taxValue > totalValue.multiply(BigDecimal("0.3")) && taxRate != null
        val tax = if (suspiciousTax || statedTax == null) taxRate else statedTax
        val taxUnit = if ((suspiciousTax || statedTax == null) && taxRate != null) ReceiptAdjustmentUnit.PERCENT else ReceiptAdjustmentUnit.AMOUNT
        val items = parseItems(lines)
        val itemAmount = items.sumOf { receiptMoney(it.amount) ?: BigDecimal.ZERO }
        val verifiedTaxBase = lines.indices.firstNotNullOfOrNull { index ->
            if (!taxableBase.containsMatchIn(lines[index])) return@firstNotNullOfOrNull null
            val value = amount(lines[index]) ?: nextAmount(lines, index) ?: return@firstNotNullOfOrNull null
            val base = receiptMoney(value) ?: return@firstNotNullOfOrNull null
            val matchesItems = items.isNotEmpty() && base.compareTo(itemAmount) == 0
            val matchesTaxSummary = taxValue != null && subtotals.any { (summaryIndex, printed) ->
                val summary = receiptMoney(printed)
                summaryIndex > index && summary != null && (base + taxValue).compareTo(summary) == 0
            }
            value.takeIf { matchesItems || matchesTaxSummary }
        }
        val subtotal = verifiedTaxBase ?: subtotals.lastOrNull()?.second
        val discountLine = lines.asReversed().firstOrNull { discountLabel.containsMatchIn(it) }
        val discountRate = discountLine?.let { percent.find(it)?.groupValues?.get(1)?.replace(',', '.') }
        val signedDiscount = itemRowRange(lines).sumOf { signedReduction(lines[it]) ?: BigDecimal.ZERO }
        val reconciledDiscount = subtotal?.let(::receiptMoney)?.let { net ->
            val gross = items.sumOf { receiptMoney(it.amount) ?: BigDecimal.ZERO }
            signedDiscount.takeIf { it.signum() > 0 && (gross - signedDiscount - net).abs() <= BigDecimal("0.05") }
        }
        val discountAmount = reconciledDiscount?.receiptAmount()
            ?: discountLine?.let { signedReduction(it)?.receiptAmount() ?: amount(it) }
        val wallet = banks.entries.firstOrNull { (term, _) ->
            Regex("""\b""" + Regex.escape(term) + """\b""", RegexOption.IGNORE_CASE).containsMatchIn(combined)
        }?.value
        return RecognizedReceipt(
            merchant = merchant?.trim('-', '*', '=', ' '),
            date = lines.sortedByDescending { dateLabel.containsMatchIn(it) }.firstNotNullOfOrNull { parseDate(it, monthFirst = usReceipt) },
            time = receiptTime(lines),
            category = inferCategory(merchant.orEmpty()) ?: inferItemCategory(items),
            total = total,
            currency = totalMatch?.second ?: lines.firstNotNullOfOrNull { currency(it) } ?: if (usReceipt) "USD" else null,
            tax = tax,
            paymentMethod = payments.firstOrNull { (_, pattern) -> lines.any(pattern::containsMatchIn) }?.first
                ?: "Cash".takeIf { paidInCash },
            walletHint = wallet,
            receiptNumber = receiptNumber.find(combined)?.groupValues?.get(1),
            subtotal = subtotal,
            taxUnit = taxUnit,
            taxRate = taxRate,
            discount = discountAmount ?: discountRate,
            discountUnit = if (discountAmount == null && discountRate != null) ReceiptAdjustmentUnit.PERCENT else ReceiptAdjustmentUnit.AMOUNT,
            items = items,
            charges = parseCharges(lines)
        )
    }

    private fun confirmsCashPayment(lines: List<String>, subtotalIndex: Int, subtotal: String): Boolean {
        val changeIndex = (subtotalIndex + 1 until lines.size).firstOrNull {
            changeLabel.containsMatchIn(lines[it])
        } ?: return false
        val change = (amount(lines[changeIndex]) ?: nextAmount(lines, changeIndex))?.let(::receiptMoney)
            ?: return false
        val tender = (changeIndex - 1 downTo subtotalIndex + 1).firstNotNullOfOrNull { index ->
            val line = lines[index]
            if (cashTenderLabel.containsMatchIn(line)) {
                return@firstNotNullOfOrNull (amount(line) ?: nextAmount(lines, index))?.let(::receiptMoney)
            }
            val printed = repeatedDenomination.matchEntire(line) ?: return@firstNotNullOfOrNull null
            if (currency(line) == null) return@firstNotNullOfOrNull null
            val label = receiptMoney(printed.groupValues[2]) ?: return@firstNotNullOfOrNull null
            receiptMoney(printed.groupValues[3])?.takeIf { it.compareTo(label) == 0 }
        } ?: return false
        val payable = receiptMoney(subtotal) ?: return false
        val paid = tender - change
        return paid.signum() > 0 && paid.compareTo(payable) == 0
    }

    fun isMerchant(value: String): Boolean {
        val line = value.trim('-', '*', '=', ' ')
        return line.length in 3..90 && line.count(Char::isLetter) >= 3 &&
            line.firstOrNull()?.isDigit() == false && !headerNoise.containsMatchIn(line) &&
            !webNoise.containsMatchIn(line) && !metadata.containsMatchIn(line) && !usPostal.containsMatchIn(line) &&
            decimal.find(line) == null && ':' !in line
    }

    private fun normalizeReceiptWidth(line: String): String = buildString(line.length) {
        for (character in line) {
            append(when (character) {
                in '\uFF01'..'\uFF5E' -> character - 0xFEE0
                '\u3000' -> ' '
                '\uFFE5' -> '¥'
                else -> character
            })
        }
    }

    private fun mergePages(pages: List<String>): List<String> {
        val result = mutableListOf<String>()
        for (page in pages) {
            val lines = page.lineSequence().map { normalizeReceiptWidth(it).trim() }.filter(String::isNotEmpty)
                .filterNot(webNoise::containsMatchIn).toList()
            val overlap = (minOf(15, result.size, lines.size) downTo 2).firstOrNull { count ->
                result.takeLast(count).map(String::lowercase) == lines.take(count).map(String::lowercase)
            } ?: 0
            result += lines.drop(overlap)
        }
        return result
    }

    private fun itemRowRange(lines: List<String>): IntRange {
        val heading = lines.indexOfFirst { itemHeading.matches(it) }
        // An invoice can show a payment summary before its actual product table.
        val date = lines.indexOfFirst { parseDate(it) != null }
        val start = heading.takeIf { it >= 0 } ?: date.takeUnless { index ->
            lines.take(index.coerceAtLeast(0)).any(::isSubtotal)
        } ?: -1
        val end = lines.indices.firstOrNull {
            it > start && (isSubtotal(lines[it]) || taxableBase.containsMatchIn(lines[it]) ||
                (!excludedTotal.containsMatchIn(lines[it]) && totalLabels.any { label -> label.containsMatchIn(lines[it]) }))
        } ?: lines.size
        return (start + 1).coerceAtMost(end) until end
    }

    private fun signedReduction(line: String): BigDecimal? {
        val text = currencyPattern.replace(line, "").trim()
        val match = trailingSignedAmount.find(text) ?: return null
        val leadingSign = match.groupValues[1].isNotEmpty()
        val separatedSign = leadingSign && text.getOrNull(match.range.first + 1)?.isWhitespace() == true
        if (separatedSign && text.take(match.range.first).any(Char::isLetter) && !discountLabel.containsMatchIn(text)) return null
        return receiptMoney(match.groupValues[1].ifBlank { match.groupValues[2] })
    }

    fun isPrintedItemCode(value: String): Boolean {
        if (value.length !in 4..32 || !itemCodeToken.matches(value)) return false
        val digitCount = value.count(Char::isDigit)
        if (digitCount == value.length) return value.length >= 5
        val minimumDigits = if (value.first().isDigit()) 2 else 1
        return digitCount >= minimumDigits && value.any(Char::isLetter) && !productSize.matches(value)
    }

    private fun itemCodeOnly(line: String): String? =
        itemCodeLabel.matchEntire(line)?.groupValues?.get(1)?.takeIf { it.any(Char::isDigit) }
            ?: line.takeIf(::isPrintedItemCode)

    private fun removeItemCode(description: String): Pair<String?, String> {
        val labelled = itemCodeLabel.find(description)?.takeIf { it.groupValues[1].any(Char::isDigit) }
        if (labelled != null) {
            val name = description.removeRange(labelled.range).trim().trim('(', ')').trim()
            return labelled.groupValues[1] to name
        }
        val leading = leadingItemCode.find(description)?.takeIf { isPrintedItemCode(it.groupValues[1]) }
            ?: return null to description
        return leading.groupValues[1] to description.drop(leading.range.last + 1).trim()
    }

    private fun parseItems(lines: List<String>): List<ReceiptLineItem> {
        val heading = lines.firstOrNull(itemHeading::matches)
        val hasHeading = heading != null
        val hasChineseQuantityColumn = heading != null && ("数量" in heading || "數量" in heading)
        val compactChineseQuantity = Regex("""^([1-9]\d{0,2})(?=[\u3400-\u9FFF])(?![號号款份杯瓶包盒個个件])(.+)$""")
        val range = itemRowRange(lines)
        val end = range.last + 1
        val itemPrefix = Regex("""^\s*\d+(?:[.)]\s*|\s+(?:[xX×]\s*)?)\p{L}""")
        val quantityLabel = Regex("""[\[(]?\s*(?:\b(?:qty|quantity|kuantiti)\b|數量|数量)\s*[:=]?\s*(\d+(?:\.\d+)?|\?)?\s*[)\]]?""", RegexOption.IGNORE_CASE)
        val quantityContinuation = Regex("""^(\d+(?:\.\d+)?)[)\]](?:\s+|$)|^(\d{1,3})$""")
        fun isProduct(line: String, hasQuantity: Boolean = false) = feeName(line) == null &&
            !isSummaryItemName(line) && signedReduction(line) == null &&
            (!(metadata.containsMatchIn(line) || discountLabel.containsMatchIn(line)) ||
                hasQuantity || itemPrefix.containsMatchIn(line))

        val rows = mutableListOf<Triple<String, String?, String?>>()
        var precedingCode: String? = null
        var index = range.first
        while (index < end) {
            var line = lines[index++]
            val codeLine = itemCodeOnly(line)
            if (codeLine != null) {
                precedingCode = codeLine
                continue
            }
            val rowCode = precedingCode
            precedingCode = null
            // Keep a wrapped quantity and its price attached to the product above it.
            if (hasHeading && decimal.find(line) == null && isProduct(line) &&
                index < end && quantityLabel.find(lines[index])?.range?.first == 0) {
                line += " " + lines[index++]
            }
            val label = quantityLabel.find(line)?.takeIf { line.take(it.range.first).count(Char::isLetter) >= 2 }
            var quantity = label?.groupValues?.get(1)?.takeIf { it.isNotBlank() }
            if (label != null) {
                line = line.removeRange(label.range).trim()
                if (quantity == null && index < end) {
                    val continuation = quantityContinuation.find(lines[index])
                    if (continuation != null) {
                        quantity = continuation.groupValues[1].ifBlank { continuation.groupValues[2] }
                        line += " " + lines[index++].drop(continuation.range.last + 1)
                    }
                }
            }
            // A price column may land on its own OCR line even without an item table heading.
            if ((hasHeading || label != null || rowCode != null || itemPrefix.containsMatchIn(line) ||
                    removeItemCode(line).first != null) &&
                decimal.find(line) == null && isProduct(line) && line.count(Char::isLetter) >= 2 && index < end) {
                nextAmount(lines, index - 1)?.let { price ->
                    line += " " + price
                    index++
                }
            }
            rows += Triple(line, quantity, rowCode)
        }
        return rows.mapNotNull { (line, explicitQuantity, rowCode) ->
            if (!isProduct(line, hasQuantity = explicitQuantity != null)) return@mapNotNull null
            val matches = decimal.findAll(line).toList()
            val last = matches.lastOrNull() ?: return@mapNotNull null
            if (line.substring(last.range.last + 1).trim().length > 3) return@mapNotNull null
            var description = line.take(last.range.first).trim()
            val unitPrice = matches.dropLast(1).lastOrNull()?.takeIf { match ->
                line.substring(match.range.last + 1, last.range.first).isBlank()
            }
            if (unitPrice != null) description = line.take(unitPrice.range.first).trim()
            description = Regex("""^\d{1,3}[.)](?:\s+|(?=\p{L}))""").replaceFirst(description.trim(), "")
            val (firstCode, afterCode) = removeItemCode(description)
            val quantityMatch = if (explicitQuantity == null) {
                Regex("""^(\d{1,4}(?:\.\d+)?)(?:\s*×\s*|\s*(?:[xX]\s*)?\s+)(.+)$""").matchEntire(afterCode)
                    ?: compactChineseQuantity.takeIf { hasChineseQuantityColumn }?.matchEntire(afterCode)
            } else null
            val quantity = explicitQuantity?.removeSuffix("?") ?: quantityMatch?.groupValues?.get(1) ?: "1"
            val initialName = quantityMatch?.groupValues?.get(2) ?: afterCode
            val (secondCode, remainingName) = if (firstCode == null) removeItemCode(initialName) else null to initialName
            val name = cleanItemName(remainingName)
            if (name.count(Char::isLetter) < 2 || name.length > 120) return@mapNotNull null
            val lineAmount = receiptMoney(last.value)
            val count = receiptMoney(quantity)?.takeIf { it.signum() > 0 }
            val each = unitPrice?.value?.let(::receiptMoney)
                ?: if (lineAmount != null && count != null) lineAmount.divide(count, 2, RoundingMode.HALF_UP) else null
            ReceiptLineItem(
                name.trim(), quantity, lineAmount?.receiptAmount().orEmpty(), each?.receiptAmount(),
                itemCode = firstCode ?: secondCode ?: rowCode
            )
        }
    }

    private fun nextAmount(lines: List<String>, index: Int): String? =
        lines.getOrNull(index + 1)?.takeIf { line ->
            currencyPattern.replace(line, "").all { it.isDigit() || it.isWhitespace() || it in ",." }
        }?.let(::amount)

    private fun currency(line: String): String? = currencyPattern.find(line)?.value?.uppercase(Locale.ROOT)?.let(currencies::get)

    private fun amount(line: String): String? {
        val decimalValue = decimal.findAll(line).lastOrNull()?.value
        if (decimalValue != null) return receiptMoney(decimalValue)?.receiptAmount()
        val marker = currencyPattern.find(line) ?: return null
        val integer = Regex("""\d[\d, ]*""").find(line, marker.range.last + 1)?.value ?: return null
        return receiptMoney(integer)?.receiptAmount()
    }

    fun parseDate(value: String): LocalDate? = parseDate(value, monthFirst = false)

    private fun parseDate(value: String, monthFirst: Boolean): LocalDate? {
        cjkDate.find(value)?.destructured?.let { (year, month, day) ->
            return makeDate(year.toInt(), month.toInt(), day.toInt())
        }
        val numeric = numberDate.find(value)?.groupValues
        if (numeric != null) {
            val first = numeric[1]
            val third = numeric[3]
            val yearFirst = first.length == 4
            val year = if (yearFirst) first.toInt() else third.toInt().let { if (third.length == 2) 2000 + it else it }
            val monthThenDay = monthFirst && !yearFirst && first.toInt() <= 12
            val month = if (monthThenDay) first.toInt() else numeric[2].toInt()
            val day = if (yearFirst) third.toInt() else if (monthThenDay) numeric[2].toInt() else first.toInt()
            return makeDate(year, month, day)
        }
        val written = writtenDate.find(value)?.groupValues ?: return null
        val month = Month.entries.indexOfFirst { it.name.take(3).equals(written[2].take(3), true) } + 1
        val year = written[3].toInt().let { if (written[3].length == 2) 2000 + it else it }
        return makeDate(year, month, written[1].toInt())
    }

    fun parseTime(value: String): LocalTime? {
        val normalized = Regex("""(?<!\w)([0-9IlOo]{1,2})\s*[:：]\s*([0-9IlOo]{2})(?::([0-9IlOo]{2}))?""").replace(value) { match ->
            fun digits(text: String) = text.replace('I', '1').replace('l', '1').replace('O', '0').replace('o', '0')
            digits(match.groupValues[1]) + ":" + digits(match.groupValues[2]) +
                if (match.groupValues[3].isNotBlank()) ":" + digits(match.groupValues[3]) else ""
        }
        val parts = clock.find(normalized)?.groupValues ?: return null
        val hour = parts[1].toInt()
        val adjusted = when (parts[4].uppercase(Locale.ROOT)) {
            "AM" -> if (hour in 1..12) hour % 12 else return null
            "PM" -> if (hour in 1..12) hour % 12 + 12 else return null
            else -> hour
        }
        return runCatching { LocalTime.of(adjusted, parts[2].toInt(), parts[3].toIntOrNull() ?: 0) }.getOrNull()
    }

    private fun makeDate(year: Int, month: Int, day: Int): LocalDate? =
        if (year in 1900..2199) runCatching { LocalDate.of(year, month, day) }.getOrNull() else null

    private fun inferItemCategory(items: List<ReceiptLineItem>): String? {
        val names = items.joinToString(" ") { it.name }
        return when {
            Regex("""\b(?:platter|striploin|fillet|rib\s*eye|rice|latte|sandwich|espresso)\b""", RegexOption.IGNORE_CASE).containsMatchIn(names) -> "Food & Dining"
            Regex("""\b(?:stationery|thermal\s+roll|ink\s+ribbon|label\s+maker|binder)\b""", RegexOption.IGNORE_CASE).containsMatchIn(names) -> "Shopping"
            else -> null
        }
    }

    private fun inferCategory(merchant: String): String? = when {
        Regex("""\b(?:grocer\w*|supermarket|hypermarket|lotus|jaya grocer|99 speedmart|mydin)\b""", RegexOption.IGNORE_CASE).containsMatchIn(merchant) -> "Groceries"
        Regex("""\b(?:cafe|coffee|restaurant|restoran|bistro|dining|food|mcdonald|starbucks|kfc|kopitiam)\b""", RegexOption.IGNORE_CASE).containsMatchIn(merchant) -> "Food & Dining"
        Regex("""\b(?:petronas|shell|caltex|petrol|parking|transit)\b""", RegexOption.IGNORE_CASE).containsMatchIn(merchant) -> "Transport"
        Regex("""\b(?:aeon|uniqlo|mr\.?\s*diy|ikea|department store)\b""", RegexOption.IGNORE_CASE).containsMatchIn(merchant) -> "Shopping"
        else -> null
    }
}
