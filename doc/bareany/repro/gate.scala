// A gate which threads wait at until it is opened, with the monitor members
// reached through `scala.Universal`
class Gate:
  private var open = false

  def pass(): Unit = Universal.synchronized(this):
    while !open do Universal.wait(this)

  def unlock(): Unit = Universal.synchronized(this):
    open = true
    Universal.notifyAll(this)

@main def Gates =
  val gate = Gate()
  val thread = Thread(() => { gate.pass(); println("passed") })
  thread.start()
  gate.unlock()
  thread.join()
