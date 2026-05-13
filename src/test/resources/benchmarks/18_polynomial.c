#include <stdio.h>

int main(void) {
    long n = 5000000L;
    long sum = 0L;
    long i = 0L;
    while (i < n) {
        sum = sum + 3 * i * i * i + 2 * i * i - 5 * i + 7;
        i = i + 1;
    }
    printf("%ld\n", sum);
    return 0;
}
