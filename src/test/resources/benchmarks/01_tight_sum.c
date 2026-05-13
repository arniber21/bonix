#include <stdio.h>

int main(void) {
    long n = 100000000L;
    long sum = 0L;
    long i = 0L;
    while (i < n) {
        sum = sum + i;
        i = i + 1;
    }
    printf("%ld\n", sum);
    return 0;
}
