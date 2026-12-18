class Cap extends caps.SharedCapability:
  def go(): Unit = ()

def use(using cap: Cap^): Unit = Guard():
  cap.go()

def plain(using cap: Cap^): Unit = Guard().plain:
  cap.go()

def pure(): Int = Guard().pure(1)

def both(using cap: Cap^): Unit = twice(cap.go(), cap.go())
