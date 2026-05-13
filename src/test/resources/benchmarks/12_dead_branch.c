#include <stdio.h>

int main(void) {
    long n = 50000000L;
    long sum = 0L;
    long i = 0L;
    while (i < n) {
        if (1) {
            sum = sum + i;
        } else {
            sum = sum - i;
            sum = sum * 0;
        }
        i = i + 1;
    }
    printf("%ld\n", sum);
    return 0;
}
