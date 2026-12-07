import language.experimental.captureChecking

def allocate(size: Int): Array[Byte]^ = new Array[Byte](size)
