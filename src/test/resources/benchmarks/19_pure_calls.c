#include <stdio.h>

long cube(long x) {
    return x * x * x;
}

long triangle(long x) {
    return (x * (x + 1)) / 2;
}

int main(void) {
    long n = 5000000L;
    long sum = 0L;
    long i = 0L;
    while (i < n) {
        sum = sum + cube(i) + triangle(i);
        i = i + 1;
    }
    printf("%ld\n", sum);
    return 0;
}
