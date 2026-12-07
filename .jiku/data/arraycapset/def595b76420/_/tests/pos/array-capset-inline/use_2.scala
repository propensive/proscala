package use
import language.experimental.captureChecking

def use(data: lib.Arr[Byte]): lib.Arr[Byte] = lib.prefix(data, 1)
