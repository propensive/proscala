package app

import scala.annotation.experimental

@experimental def preview: String = "preview"

object Show:
  def main(args: Array[String]): Unit = println(preview)
