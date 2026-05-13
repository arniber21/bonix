#include <stdio.h>

long steps(long n) {
    long count = 0L;
    while (n > 1) {
        if ((n / 2) * 2 == n) {
            n = n / 2;
        } else {
            n = 3 * n + 1;
        }
        count = count + 1;
    }
    return count;
}

int main(void) {
    long upper = 100000L;
    long sum = 0L;
    long i = 1L;
    while (i <= upper) {
        sum = sum + steps(i);
        i = i + 1;
    }
    printf("%ld\n", sum);
    return 0;
}
