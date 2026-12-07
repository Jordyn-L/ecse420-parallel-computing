// Question 3
package ca.mcgill.ecse420.a3;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

public class BoundedLockBasedQueue<T> {

    // fixed capacity
    private final int capacity; 
    // shared between threads, tracking size of queue (0 to capacity)
    private final AtomicInteger size;
    // circular array 
    private T[] items; 
    // only accessed under deqLock
    // location of next item to dequeue
    private int head; 
    // only accessed under enqLock
    // location of next item to enqueue
    private int tail;

    // Locks
    // protects shared tail
    private final ReentrantLock enqLock;
    // protects shared head
    private final ReentrantLock deqLock;

    //condition variables
    // pause thread until queue is notFull (for enqueue)
    private final Condition notFullCondition;
    // pause thread until queue is notEmpty (for dequeue)
    private final Condition notEmptyCondition;

    
    public static void main(String[] args) throws InterruptedException {
        
        // Example use (only one thread)
        BoundedLockBasedQueue<Integer> queue = new BoundedLockBasedQueue<>(10);

        for (int i = 0; i < 10; i++) {
            queue.enq(i);
        }
        
        System.out.println("head: " + queue.head); 
        System.out.println("size: " + queue.size.get());
        System.out.println("deq: " + queue.deq());
        System.out.println("deq: " + queue.deq());
        System.out.println("size: " + queue.size.get()); 
        System.out.println("head: " + queue.head);   
    }

    // constructor
    // because of the cast from Object to T
    @SuppressWarnings("unchecked")
    public BoundedLockBasedQueue(int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be greater than 0");
        }
        this.capacity = capacity;
        this.size = new AtomicInteger(0);
        this.head = 0;
        this.tail = 0;

        // casting because of compiler error
        this.items = (T[]) new Object[capacity];

        // locks
        this.enqLock = new ReentrantLock(); // no order
        this.deqLock = new ReentrantLock();

        // conditions
        this.notFullCondition = this.enqLock.newCondition();
        this.notEmptyCondition = this.deqLock.newCondition();

    }
    
    /**
     * Question 3.1 Enqueues x to the end of the queue, if the queue is not full 
     * and wakes up dequeuers if needed.
     * 
     * @param x value written to the queue at the tail
     * 
     */
    public void enq(T x) throws InterruptedException {
        boolean mustWakeDequeuers = false;

        // get the lock
        enqLock.lock();
        try {
            // wait, full queue
            while (size.get() == capacity) {
               notFullCondition.await();
            }

            // insert at the tail
            items[tail] = x;

            // increment tail (loops around with modulo) and size
            tail = (tail + 1) % capacity;
            // wake dequeuer if size was previously 0
            if (size.getAndIncrement() == 0) {
                mustWakeDequeuers = true;
            }

        } finally {
            // prevent deadlock
            enqLock.unlock();
        }

        if (mustWakeDequeuers) {
            // need the lock to change condition
            deqLock.lock();
            try {
                notEmptyCondition.signalAll();
            } finally {
                deqLock.unlock();
            }
        }

    }

    /**
     * Question 3.1 dequeues the value at the head, if the queue is not empty 
     * and wakes up enqueuers if needed.
     * 
     * @return the value of the dequeued item
     * 
     */
    public T deq() throws InterruptedException{
        T result;
        boolean mustWakeEnqueuers = false;

        deqLock.lock();
        try {
            // wait, empty queue
            while (size.get() == 0) {
                notEmptyCondition.await();
            }

            // remove head
            result = items[head];
            items[head] = null;

            // increment head (loop with modulo)
            head = (head + 1) % capacity;
            
            // decrement size and wake enq if queue was full
            if (size.getAndDecrement() == capacity) {
                mustWakeEnqueuers = true;
            }

        } finally {
            deqLock.unlock();
        }

        // wake enqueuers
        if (mustWakeEnqueuers) { 
            enqLock.lock();
            try {
                // room now for enqueue
                notFullCondition.signalAll();
            } finally {
                enqLock.unlock();
            }
            
        }

        return result;
    }

}