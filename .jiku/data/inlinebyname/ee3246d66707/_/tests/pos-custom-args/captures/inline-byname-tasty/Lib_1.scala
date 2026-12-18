// An inline method's by-name parameter which is itself `inline`, to be called from another
// compilation run: its capture set must survive the method type's being read from TASTy.

class Guard():
  inline def apply[result](inline block: => result): result = block
  inline def pure[result](inline block: -> result): result = block
  inline def plain[result](block: => result): result = block

inline def twice[result](inline first: => result, inline second: => result): result =
  first
  second
