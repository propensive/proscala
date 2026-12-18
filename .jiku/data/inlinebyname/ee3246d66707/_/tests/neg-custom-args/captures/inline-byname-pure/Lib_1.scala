// A pure by-name parameter of an inline method stays pure when read from TASTy.

class Guard():
  inline def pure[result](inline block: -> result): result = block
