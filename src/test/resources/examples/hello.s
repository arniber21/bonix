.intel_syntax noprefix
.text
.globl _Imain_paai
_Imain_paai:
    push rbp
    mov rbp, rsp
_bb__Imain_paai_0:
    lea rax, [rip + array_const0]
    lea rdi, qword ptr [rax + 8]
    leave
    jmp _Iprintln_pai

.data
.align 8
array_const0:
    .quad 14
    .quad 72
    .quad 101
    .quad 108
    .quad 108
    .quad 111
    .quad 44
    .quad 32
    .quad 66
    .quad 111
    .quad 32
    .quad 78
    .quad 105
    .quad 120
    .quad 33
