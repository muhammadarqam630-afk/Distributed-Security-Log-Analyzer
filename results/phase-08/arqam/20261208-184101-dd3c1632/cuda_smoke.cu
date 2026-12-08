#include <cuda_runtime.h>
#include <stdio.h>

#define CHECK(call) do { \
    cudaError_t err = (call); \
    if (err != cudaSuccess) { \
        printf("CUDA ERROR: %s\n", cudaGetErrorString(err)); \
        return 1; \
    } \
} while (0)

__global__ void testKernel(int* result) {
    int index = threadIdx.x + blockIdx.x * blockDim.x;

    if (index < 1024) {
        result[index] = index * 2;
    }
}

int main() {

    cudaDeviceProp properties;

    CHECK(cudaGetDeviceProperties(&properties, 0));

    printf("====================================\n");
    printf("DSLA CUDA SMOKE TEST\n");
    printf("====================================\n");

    printf("GPU: %s\n", properties.name);

    printf("Compute Capability: %d.%d\n",
           properties.major, properties.minor);

    printf("GPU Multiprocessors: %d\n",
           properties.multiProcessorCount);

    printf("Global Memory: %.2f GB\n",
           properties.totalGlobalMem / 1073741824.0);

    int* deviceResult;
    int hostResult[1024];

    CHECK(cudaMalloc((void**)&deviceResult,
                     1024 * sizeof(int)));

    testKernel<<<4, 256>>>(deviceResult);

    CHECK(cudaGetLastError());
    CHECK(cudaDeviceSynchronize());

    CHECK(cudaMemcpy(hostResult, deviceResult,
                     1024 * sizeof(int),
                     cudaMemcpyDeviceToHost));

    int errors = 0;

    for (int i = 0; i < 1024; i++) {
        if (hostResult[i] != i * 2) {
            errors++;
        }
    }

    CHECK(cudaFree(deviceResult));

    printf("Grid Blocks: 4\n");
    printf("Threads Per Block: 256\n");
    printf("Total GPU Threads: 1024\n");
    printf("Validation Errors: %d\n", errors);

    if (errors == 0) {
        printf("CUDA SMOKE TEST: PASS\n");
    } else {
        printf("CUDA SMOKE TEST: FAIL\n");
    }

    printf("====================================\n");

    return errors == 0 ? 0 : 1;
}
