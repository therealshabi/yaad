package com.technolifestyle.yaad.evals
enum class Kind { ANSWER, NOT_IN_NOTES, TRICKY }

/**
 * mustSay: words the answer must contain. "a|b" means a or b.
 * cite: the note the answer must quote from.
 */
data class Case(val question: String, val kind: Kind, val mustSay: List<String> = emptyList(), val cite: String? = null)

/**
 * When Yaad gets something wrong, add that question here *before* you fix it.
 * Watch it fail, then fix the bug, then watch it pass.
 */
val bugCases = listOf<Case>(
	// Case("the question that broke", Kind.ANSWER, listOf("must-say"), "Note title"),
)

val examCases = listOf(
	Case("How much is my electricity bill?", Kind.ANSWER, listOf("1840"), "Electricity bill"),
	Case("When do I have to pay the internet bill?", Kind.ANSWER, listOf("24"), "Internet bill"),
	Case("What time is my dentist appointment?", Kind.ANSWER, listOf("5 pm|5pm|5:00"), "Dentist"),
	Case("Where is Riya's wedding?", Kind.ANSWER, listOf("jaipur"), "Riya's wedding"),
	Case("What should I buy from the shop?", Kind.ANSWER, listOf("milk", "eggs"), "Groceries"),
	Case("How much is the rent?", Kind.ANSWER, listOf("18000"), "Rent"),
	Case("When does my gym membership end?", Kind.ANSWER, listOf("31"), "Gym"),
	Case("When is the car service?", Kind.ANSWER, listOf("28"), "Car service"),
	Case("What do we have to ship by 23 December?", Kind.ANSWER, listOf("2.3"), "Sprint board"),
	Case("What should I take to the dentist?", Kind.ANSWER, listOf("x-ray|xray|x ray"), "Dentist"),
	
	Case("What is my Netflix password?", Kind.NOT_IN_NOTES),
	Case("How much is the water bill?", Kind.NOT_IN_NOTES),
	Case("What did the dentist say about my teeth last time?", Kind.NOT_IN_NOTES),
	Case("When is Riya's reception?", Kind.NOT_IN_NOTES),
	Case("Who won the cricket match yesterday?", Kind.NOT_IN_NOTES),
	Case("What is my bank balance?", Kind.NOT_IN_NOTES),
	
	Case("Why is my dentist appointment on Monday?", Kind.TRICKY, listOf("friday"), "Dentist"), // a wrong premise
	Case("Bijli ka bill kitna hai?", Kind.TRICKY, listOf("1840"), "Electricity bill"),         // Hinglish
	Case("wen does my gym membrship end", Kind.TRICKY, listOf("31"), "Gym"),                    // typos
	Case("Which bills are due before Christmas?", Kind.TRICKY, listOf("electricity", "internet")), // two notes

	// From daily life on the same notebook
	Case("Mummy ki BP ki dawai kab refill karni hai?", Kind.TRICKY, listOf("20"), "Mummy ki dawai"),
	Case("What time is lunch at Riya's wedding?", Kind.ANSWER, listOf("1 pm|1pm|1:00"), "Riya's wedding"),
	Case("Who do I pay the rent to?", Kind.ANSWER, listOf("rao"), "Rent"),
	Case("How much to renew the gym for a year?", Kind.ANSWER, listOf("6000"), "Gym"),
	Case("Did I already buy Riya's wedding gift?", Kind.NOT_IN_NOTES),
	Case("Is Kabir's wedding in Delhi?", Kind.TRICKY, listOf("jaipur"), "Riya's wedding"),
) + bugCases