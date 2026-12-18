import language.experimental.captureChecking

class Guard():
  inline def apply[result](inline block: => result): result = block
