.intel_syntax noprefix
.text
.globl _Imain_paai
_Imain_paai:
    push rbp
    mov rbp, rsp
_bb__Imain_paai_0:
_bb__Ianswer_i_1_inl0:
_inl0_post:
    mov rdi, 42
    call _IunparseInt_aii
    mov rdi, 42
    call _Iprintln_pai
    leave
    ret

.globl _Ianswer_i
_Ianswer_i:
    push rbp
    mov rbp, rsp
_bb__Ianswer_i_1:
    mov rax, 42
    leave
    ret

