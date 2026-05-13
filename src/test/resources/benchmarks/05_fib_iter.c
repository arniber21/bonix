#include <stdio.h>

int main(void) {
    long n = 10000000L;
    long a = 0L, b = 1L;
    long i = 0L;
    while (i < n) {
        long c = a + b;
        a = b;
        b = c;
        i = i + 1;
    }
    printf("%ld\n", a);
    return 0;
}
