import language.experimental.captureChecking

class Cap extends caps.SharedCapability:
  def go(): Unit = ()

def use(using cap: Cap^): Unit = Guard():
  cap.go()
