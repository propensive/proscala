class Cap extends caps.SharedCapability:
  def go(): Unit = ()

def use(using cap: Cap^): Unit = Guard().pure:
  cap.go() // error
