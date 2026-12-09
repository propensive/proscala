// Nor called: a hash agrees with one equality only.
def hashCodeOf(value: Any): Int = value.hashCode
def hashOf(text: String): Int = text.##
