#include <stdio.h>

int main(void) {
    long n = 30000000L;
    long sum = 0L;
    long i = 1L;
    while (i <= n) {
        sum = sum + (i / 8) + (i / 16) + (i / 4);
        i = i + 1;
    }
    printf("%ld\n", sum);
    return 0;
}
