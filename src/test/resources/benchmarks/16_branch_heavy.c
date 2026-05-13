#include <stdio.h>

int main(void) {
    long n = 30000000L;
    long sum = 0L;
    long i = 0L;
    while (i < n) {
        if ((i / 2) * 2 == i) {
            sum = sum + i;
        } else {
            if ((i / 3) * 3 == i) {
                sum = sum + 2 * i;
            } else {
                sum = sum - i;
            }
        }
        i = i + 1;
    }
    printf("%ld\n", sum);
    return 0;
}
