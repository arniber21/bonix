#include <stdio.h>

int main(void) {
    long n = 50000000L;
    long acc = 1L;
    long i = 1L;
    while (i <= n) {
        acc = (acc * 17 + i) % 1000003;
        i = i + 1;
    }
    printf("%ld\n", acc);
    return 0;
}
