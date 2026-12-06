class Lock

def pause(lock: Lock): Unit = lock.synchronized:
  lock.wait()
