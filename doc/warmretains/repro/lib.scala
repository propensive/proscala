package lib

import language.experimental.captureChecking

trait Tactic extends caps.SharedCapability

class Box(val run: () => Int)

def keep(tactic: Tactic): Box^{tactic} = Box(() => 1)
