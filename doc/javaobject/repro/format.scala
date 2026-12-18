import language.experimental.captureChecking

def decimal(number: Int): String = String.format("%d", number)
def hex(byte: Byte, long: Long): String = String.format("%02x %016x", byte, long)
