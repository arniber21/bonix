#include <stdio.h>

int main(void) {
    long n = 10000000L;
    long sum = 0L;
    long product = 1L;
    long i = 1L;
    while (i <= n) {
        if ((i / 4) * 4 == i) {
            sum = sum + i * 8;
        } else {
            sum = sum + i / 2;
        }
        product = (product + i) % 1000000007;
        i = i + 1;
    }
    printf("%ld\n", sum + product);
    return 0;
}
