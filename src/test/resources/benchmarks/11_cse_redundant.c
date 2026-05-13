#include <stdio.h>

int main(void) {
    long n = 30000000L;
    long sum = 0L;
    long i = 0L;
    while (i < n) {
        sum = sum + ((i + 1) * (i + 2)) + ((i + 1) * (i + 2));
        i = i + 1;
    }
    printf("%ld\n", sum);
    return 0;
}
