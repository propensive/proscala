package lib

import language.experimental.captureChecking

// `Object^{a, b}`: a capture set of two
class Several(val a: Object^, val b: Object^, val both: Object^{a, b})
