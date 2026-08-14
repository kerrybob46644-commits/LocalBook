package com.liuguang.ledger.notify

class TransferDetector private constructor() {

    class Event(
        val time: Long,
        val pkg: String,
        val label: String,
        val direction: PaymentDetector.Direction,
        val amountCents: Long
    ) {
        @Volatile
        var acted: Boolean = false
    }

    class Pair(val from: Event, val to: Event)

    private val pending = mutableListOf<Event>()

    @Synchronized
    fun evaluate(event: Event): Pair? {
        val now = System.currentTimeMillis()
        pending.removeAll { now - it.time > 12_000 }
        val partner = pending.firstOrNull {
            it.amountCents == event.amountCents &&
                it.direction != event.direction &&
                it.pkg != event.pkg
        }
        if (partner != null) {
            pending.remove(partner)
            if (partner.acted || event.acted) return null
            return if (event.direction == PaymentDetector.Direction.EXPENSE) {
                Pair(event, partner)
            } else {
                Pair(partner, event)
            }
        }
        pending.add(event)
        return null
    }

    @Synchronized
    fun markActed(event: Event) {
        pending.firstOrNull { it === event }?.acted = true
    }

    companion object {
        val instance = TransferDetector()
    }
}
