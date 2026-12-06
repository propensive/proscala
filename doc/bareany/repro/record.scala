import scala.language.dynamics

// A record whose fields are selected by name
class Record(fields: Map[String, String]) extends Dynamic:
  def selectDynamic(name: String): String = fields(name)

class Bell

extension (bell: Bell) def notify(message: String): String = s"ding: $message"

// A method which an inherited `notifyAll` would shadow inside a class
def notifyAll(count: Int): String = s"told $count"

class Town:
  def announce(): String = notifyAll(3)

@main def Test =
  val record = Record(Map("notify" -> "daily", "wait" -> "an hour"))
  val notify: String = record.notify
  val wait: String = record.wait
  println(s"$notify; $wait; ${Bell().notify("supper")}; ${Town().announce()}")
