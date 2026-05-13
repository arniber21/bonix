#include <stdio.h>
#include <stdbool.h>

bool is_odd(long n);

bool is_even(long n) {
    if (n == 0) {
        return true;
    }
    return is_odd(n - 1);
}

bool is_odd(long n) {
    if (n == 0) {
        return false;
    }
    return is_even(n - 1);
}

int main(void) {
    long n = 200L;
    long iters = 100000L;
    long count = 0L;
    long k = 0L;
    while (k < iters) {
        if (is_even(n)) {
            count = count + 1;
        }
        k = k + 1;
    }
    printf("%ld\n", count);
    return 0;
}
