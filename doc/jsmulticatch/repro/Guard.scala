object Guard:
  // one case for two unrelated exceptions, whose join is RuntimeException
  def attempt(action: () => Unit): String =
    try
      action()
      "completed"
    catch case _: (IndexOutOfBoundsException | NegativeArraySizeException) => "caught"
