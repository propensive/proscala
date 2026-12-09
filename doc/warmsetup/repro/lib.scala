package lib

import language.experimental.captureChecking

trait Tactic extends caps.SharedCapability

def safely[result](body: Tactic ?=> result): result = body(using new Tactic {})
def parse(text: String)(using Tactic): Int = text.length
