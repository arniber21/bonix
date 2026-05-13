#include <stdio.h>

long square(long x) {
    return x * x;
}

int main(void) {
    long n = 50000000L;
    long sum = 0L;
    long i = 0L;
    while (i < n) {
        sum = sum + i + square(7L);
        i = i + 1;
    }
    printf("%ld\n", sum);
    return 0;
}
