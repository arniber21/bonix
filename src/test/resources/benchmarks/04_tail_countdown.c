#include <stdio.h>

long count_down(long n, long acc) {
    if (n <= 0) {
        return acc;
    }
    return count_down(n - 1, acc + n);
}

int main(void) {
    printf("%ld\n", count_down(20000000L, 0L));
    return 0;
}
