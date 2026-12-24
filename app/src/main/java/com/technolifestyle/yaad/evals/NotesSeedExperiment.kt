package com.technolifestyle.yaad.evals

import com.technolifestyle.yaad.database.Note

data class SeedNote(
	val title: String,
	val text: String,
	val kind: String = "other",
	val date: String? = null,
	val amount: Double? = null,
	val todos: String = "",
)

data class SeedProbe(
	val question: String,
	val noteTitle: String,
	val kind: String, // lexical | name_or_number | no_shared_words
)

/**
 * 15 typed notes for Day 18 search evaluation.
 * Mix of short/long bodies, multi-line todos, bills with amounts, invites with names.
 */
val day18Notes = listOf(
	SeedNote(
		title = "Dentist with Dr Mehta",
		text = """
			Appointment with Dr Mehta at Clinic Care, second floor, on Friday at 5pm.
			Bring the insurance card and the previous X-ray CD if you still have it.
			Parking is behind the building; take token from the gate.
		""".trimIndent(),
		kind = "invite",
		date = "2026-12-19",
		todos = "Bring insurance card\nBring previous X-ray if available",
	),
	SeedNote(
		title = "Electricity bill Dec",
		text = """
			BSES Rajdhani bill for December.
			Consumer name on the bill: Shahbaz Hussain.
			Total due 1840 rupees by the 18th. Late fee applies after that.
			Account number 992341. Pay online or at the counter.
		""".trimIndent(),
		kind = "bill",
		date = "2026-12-18",
		amount = 1840.0,
		todos = "Pay BSES by 18th\nSave payment receipt",
	),
	SeedNote(
		title = "Riya wedding invite",
		text = """
			You are invited to the wedding of Riya and Kabir.
			Venue: The Grand, banquet hall B, on 28 Dec, 7pm onwards.
			RSVP to Priya by next Monday. Dress code: festive formal.
			Gift registry mentioned on the card but optional.
		""".trimIndent(),
		kind = "invite",
		date = "2026-12-28",
		todos = "RSVP to Priya\nDecide gift",
	),
	SeedNote(
		title = "Grocery list",
		text = "Milk, eggs, bread, tomatoes, coriander, and washing powder from the kirana near the metro.",
		kind = "other",
		todos = "Buy groceries",
	),
	SeedNote(
		title = "Mom medicine refill",
		text = """
			Buy Mom's blood pressure tablets from Apollo Pharmacy.
			Medicine name on the strip: Amlodipine 5mg. Two strips.
			Ask the pharmacist if they have the same brand as last month.
		""".trimIndent(),
		kind = "other",
		todos = "Pick up Amlodipine 5mg\nAsk for same brand",
	),
	SeedNote(
		title = "Kitchen sink leak",
		text = """
			Kitchen sink keeps dripping under the cabinet.
			Call plumber Ramesh — he visited last month for the bathroom tap.
			He said Sunday morning works. Keep a bucket under the pipe until then.
		""".trimIndent(),
		kind = "whiteboard",
		todos = "Call Ramesh\nPut bucket under sink",
	),
	SeedNote(
		title = "Login crash fix",
		text = """
			Production login crash after yesterday's deploy.
			Stack trace pointed to null session token on retry.
			Hotfix shipped at 11pm. Watch error rates in the dashboard overnight.
			Rollback plan is still the previous build if spikes continue.
		""".trimIndent(),
		kind = "whiteboard",
		todos = "Watch error rates overnight\nKeep rollback build ready",
	),
	SeedNote(
		title = "Quarterly OKRs",
		text = "Quarterly OKRs due Friday. Draft goals for search quality and note capture. Share with the team before standup.",
		kind = "other",
		date = "2026-12-19",
		todos = "Draft OKRs\nShare before standup",
	),
	SeedNote(
		title = "Goa flight",
		text = """
			Indigo 6E 204 to Goa on Saturday, departs 7:40am from T1.
			Seat 14A. Web check-in opens 48 hours before.
			Reach the airport by 5:30. Carry boarding pass on phone.
		""".trimIndent(),
		kind = "invite",
		date = "2026-12-20",
		todos = "Web check-in\nReach airport by 5:30",
	),
	SeedNote(
		title = "Hotel near station",
		text = """
			Hotel booking near the railway station for two nights.
			Confirmation code HTL8821. Breakfast included.
			Check-in after 2pm. Mention the code at the front desk.
		""".trimIndent(),
		kind = "other",
		todos = "Keep confirmation HTL8821",
	),
	SeedNote(
		title = "School fees March",
		text = """
			School fees pending for March term.
			Amount 12500 including activity charges.
			Pay via UPI to the school office account before the notice deadline.
		""".trimIndent(),
		kind = "bill",
		amount = 12500.0,
		todos = "Pay school fees 12500\nScreenshot UPI receipt",
	),
	SeedNote(
		title = "Passport renewal",
		text = "Passport renewal appointment at the PSK. Token number A47. Carry old passport and printout of the appointment.",
		kind = "invite",
		todos = "Carry old passport\nPrint appointment sheet",
	),
	SeedNote(
		title = "Wifi router restart",
		text = """
			Home Wi-Fi router keeps restarting every few hours.
			Already tried a full power cycle and moved it away from the microwave.
			Lights blink red then reboot. May need a new power adapter — same 12V rating.
		""".trimIndent(),
		kind = "other",
		todos = "Buy matching 12V adapter if needed",
	),
	SeedNote(
		title = "Team standup notes",
		text = """
			Standup board from Thursday:
			- Shahbaz owns search eval and Recall@5 write-up
			- Anika owns OCR polish on blurry bills
			- Ship both by Thursday evening
			Blockers: embedding model load time on older phones.
		""".trimIndent(),
		kind = "whiteboard",
		todos = "Ship search eval by Thursday\nNote model load blocker",
	),
	SeedNote(
		title = "Diwali gifts",
		text = "Diwali gifts for the neighbours. Sweets box and a small plant for the Sharmas on the second floor. Deliver before Saturday evening.",
		kind = "other",
		todos = "Buy sweets box\nBuy small plant\nDeliver to Sharmas",
	),
)

/**
 * 10 evaluation questions.
 * Includes name/number probes and paraphrases with almost no shared content words.
 */
val day18Probes = listOf(
	SeedProbe("When is the dentist with Dr Mehta?", "Dentist with Dr Mehta", "name_or_number"),
	SeedProbe("How much is the BSES bill totaling 1840?", "Electricity bill Dec", "name_or_number"),
	SeedProbe("Where is Riya getting married?", "Riya wedding invite", "name_or_number"),
	SeedProbe("What should I buy from the kirana?", "Grocery list", "lexical"),
	SeedProbe("Need tablets for mother's BP", "Mom medicine refill", "no_shared_words"),
	SeedProbe("Who fixes the dripping faucet?", "Kitchen sink leak", "no_shared_words"),
	SeedProbe("Which flight goes to Goa?", "Goa flight", "lexical"),
	SeedProbe("What is confirmation HTL8821 for?", "Hotel near station", "name_or_number"),
	SeedProbe("How much school money is pending?", "School fees March", "no_shared_words"),
	SeedProbe("Who owns the search evaluation work?", "Team standup notes", "lexical"),
)

fun SeedNote.toNote() = Note(
	kind = kind,
	title = title,
	text = text,
	date = date,
	amount = amount,
	todos = todos,
	photoPath = null,
	tag = "",
)
