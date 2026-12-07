//> using options -Zexplanation-givens

import Givens.given

// A search for a type which is itself an error has nothing to explain: the error in the type
// is the one reported, and the explanation given is not expanded for it.
def erroneousTest = summon[Unknown[Int]] // error

def erroneousNegation = summon[scala.util.NotGiven[Unknown[Int]]] // error
