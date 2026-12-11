package com.reachtechlabs.crackers

// Legacy exports and the bundled inventory can contain unquoted inch marks.
private const val CSV_FIELD = """("(?:[^"]++|"")*+"|(?!")[^,\r\n]*+)"""
private val inventoryRecord = Regex(
    """$CSV_FIELD,$CSV_FIELD,$CSV_FIELD,$CSV_FIELD(?:\r\n|\r|\n|\z)"""
)
private val blankLine = Regex("""[ \t]*(?:\r\n|\r|\n)""")

internal fun parseInventoryCsv(csv: String): List<InventoryItem> {
    val items = mutableListOf<InventoryItem>()
    var offset = if (csv.startsWith('\uFEFF')) 1 else 0
    var row = 0
    while (offset < csv.length) {
        row++
        val blank = blankLine.matchAt(csv, offset)
        if (blank != null) {
            offset = blank.range.last + 1
            continue
        }

        val record = requireNotNull(inventoryRecord.matchAt(csv, offset)) {
            "CSV row $row must contain four valid fields"
        }
        val (id, name, mrp, sellingPrice) = record.destructured
        items.add(
            InventoryItem(
                id = requireNotNull(decodeField(id).trim().toIntOrNull()) {
                    "CSV row $row has an invalid cracker ID"
                },
                name = decodeField(name),
                mrp = parsePrice(mrp, row, "MRP"),
                sellingPrice = parsePrice(sellingPrice, row, "selling price")
            )
        )
        offset = record.range.last + 1
    }
    return items
}

private fun decodeField(field: String): String =
    if (field.startsWith('"')) field.substring(1, field.length - 1).replace("\"\"", "\"") else field

private fun parsePrice(field: String, row: Int, label: String): Double {
    val price = decodeField(field).trim().toDoubleOrNull()
    require(price != null && price.isFinite()) { "CSV row $row has an invalid $label" }
    return price
}

internal fun writeInventoryCsv(items: List<InventoryItem>, writer: Appendable) {
    for (item in items) {
        val name = item.name.replace("\"", "\"\"")
        writer.append("${item.id},\"${name}\",${item.mrp},${item.sellingPrice}\r\n")
    }
}
