#include <stdio.h>

int main(void) {
    long a[8] = {0, 0, 0, 0, 0, 0, 0, 0};
    long n = sizeof(a) / sizeof(a[0]);
    long iters = 5000L;
    long total = 0L;
    long k = 0L;
    while (k < iters) {
        long i = 0L;
        while (i < n) {
            total = total + a[i] + i;
            i = i + 1;
        }
        k = k + 1;
    }
    printf("%ld\n", total);
    return 0;
}
