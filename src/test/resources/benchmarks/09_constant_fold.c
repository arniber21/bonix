#include <stdio.h>

int main(void) {
    long n = 50000000L;
    long sum = 0L;
    long i = 0L;
    while (i < n) {
        sum = sum + i + (3 + 4 * 5 - 7);
        i = i + 1;
    }
    printf("%ld\n", sum);
    return 0;
}
