#include <stdio.h>

int main(void) {
    long a[16] = {3, 7, 2, 8, 1, 9, 4, 6, 5, 0, 11, 13, 12, 10, 14, 15};
    long n = 16;
    long iters = 1000000L;
    long sum = 0L;
    long k = 0L;
    while (k < iters) {
        long max = a[0];
        long i = 1L;
        while (i < n) {
            if (a[i] > max) {
                max = a[i];
            }
            i = i + 1;
        }
        sum = sum + max;
        k = k + 1;
    }
    printf("%ld\n", sum);
    return 0;
}
