#include <stdio.h>

long gcd(long a, long b) {
    if (b == 0) {
        return a;
    }
    return gcd(b, a % b);
}

int main(void) {
    long n = 1000000L;
    long sum = 0L;
    long i = 1L;
    while (i <= n) {
        sum = sum + gcd(i, 12345L);
        i = i + 1;
    }
    printf("%ld\n", sum);
    return 0;
}
