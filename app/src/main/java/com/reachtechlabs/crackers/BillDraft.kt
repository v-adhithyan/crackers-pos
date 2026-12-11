package com.reachtechlabs.crackers

internal data class BillLine(val product: InventoryItem, val quantity: Int) {
    val total: Double get() = product.sellingPrice * quantity
}

internal class BillDraft {
    private val entries = mutableListOf<BillLine>()
    val lines: List<BillLine> get() = entries
    val total: Double get() = entries.sumOf { it.total }

    fun add(product: InventoryItem, quantity: Int): Boolean {
        if (quantity <= 0) return false
        val index = entries.indexOfFirst {
            it.product.id == product.id && it.product.sellingPrice == product.sellingPrice
        }
        if (index == -1) {
            entries.add(BillLine(product, quantity))
            return true
        }
        val existing = entries[index]
        if (quantity > Int.MAX_VALUE - existing.quantity) return false
        entries[index] = existing.copy(quantity = existing.quantity + quantity)
        return true
    }

    fun setQuantity(index: Int, quantity: Int): Boolean {
        if (quantity <= 0) return false
        entries[index] = entries[index].copy(quantity = quantity)
        return true
    }

    fun remove(index: Int) {
        entries.removeAt(index)
    }

    fun clear() = entries.clear()

    fun toBill(date: Long, discountRate: Double): Bill {
        val subtotal = total
        val discount = subtotal * discountRate
        return Bill(
            items = buildString {
                entries.forEachIndexed { index, line ->
                    val name = line.product.name.take(12)
                    appendLine("${index + 1}. $name: ₹${line.product.sellingPrice} * ${line.quantity} = ₹${line.total}")
                }
            },
            totalAmount = subtotal - discount,
            date = date,
            discount = discount
        )
    }
}
