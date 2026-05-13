.intel_syntax noprefix
.text
.globl _Imain_p
_Imain_p:
    push rbp
    mov rbp, rsp
_bb__Imain_p_0:
    lea rax, [rip + array_const0]
    lea rdi, qword ptr [rax + 8]
    leave
    jmp _Iprintln_pai

.data
.align 8
array_const0:
    .quad 4
    .quad 116
    .quad 101
    .quad 115
    .quad 116
