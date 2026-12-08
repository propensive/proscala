package lib

object Unset

opaque type Optional[value] = value | Unset.type | base.Text
opaque type Other = Int

def keep[value](value: Optional[value]): Optional[value] = value
def other(value: Other): Other = value
