#include <stdio.h>

int main(void) {
    long n = 5000L;
    long total = 0L;
    long i = 0L;
    while (i < n) {
        long j = 0L;
        while (j < n) {
            total = total + 1;
            j = j + 1;
        }
        i = i + 1;
    }
    printf("%ld\n", total);
    return 0;
}
