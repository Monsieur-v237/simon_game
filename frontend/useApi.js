/**
 * Utility function for making API requests with fetch
 * @param {string} url - The API endpoint URL
 * @param {Object} options - Request options
 * @param {string} options.method - HTTP method (GET, POST, PUT, DELETE, etc.)
 * @param {Object|string} options.body - Request body (will be stringified if object)
 * @param {Object} options.headers - Additional headers
 * @param {AbortController} options.controller - Abort controller for request cancellation
 * @returns {Promise<{data: any, error: string|null, isLoading: boolean}>}
 */
async function useApi(url, options = {}) {
    // Default options
    const defaultOptions = {
        method: 'GET',
        headers: {
            'Content-Type': 'application/json',
        },
        credentials: 'include', // Include cookies for authentication
    };

    // Merge options with defaults
    const requestOptions = {
        ...defaultOptions,
        ...options,
        headers: {
            ...defaultOptions.headers,
            ...options.headers,
        },
    };

    // Handle body serialization
    if (requestOptions.body && typeof requestOptions.body === 'object') {
        requestOptions.body = JSON.stringify(requestOptions.body);
    }

    // Initialize return object
    let result = {
        data: null,
        error: null,
        isLoading: true,
    };

    try {
        // Make the fetch request
        const response = await fetch(url, requestOptions);

        // Check if request was successful
        if (!response.ok) {
            let errorMessage;
            try {
                // Try to parse error as JSON first
                const errorData = await response.json();
                errorMessage = errorData.errorMsg || errorData.message || errorData.error || `HTTP ${response.status}: ${response.statusText}`;
            } catch {
                // Fallback to text if JSON parsing fails
                try {
                    errorMessage = await response.text() || `HTTP ${response.status}: ${response.statusText}`;
                } catch {
                    errorMessage = `HTTP ${response.status}: ${response.statusText}`;
                }
            }

            result.error = errorMessage;
            result.isLoading = false;
            return result;
        }

        // Parse successful response
        let data;
        const contentType = response.headers.get('content-type');

        if (contentType && contentType.includes('application/json')) {
            data = await response.json();
        } else {
            data = await response.text();
        }

        result.data = data;
        result.error = null;
        result.isLoading = false;

    } catch (error) {
        // Handle network errors, timeouts, etc.
        result.error = error.message || 'Network error occurred';
        result.isLoading = false;
    }

    return result;
}

/**
 * Convenience methods for common HTTP verbs
 */
let api = {
    /**
     * GET request
     */
    get: (url, options = {}) => useApi(url, { ...options, method: 'GET' }),

    /**
     * POST request
     */
    post: (url, body, options = {}) => useApi(url, { ...options, method: 'POST', body }),

    /**
     * PUT request
     */
    put: (url, body, options = {}) => useApi(url, { ...options, method: 'PUT', body }),

    /**
     * DELETE request
     */
    delete: (url, options = {}) => useApi(url, { ...options, method: 'DELETE' }),

    /**
     * PATCH request
     */
    patch: (url, body, options = {}) => useApi(url, { ...options, method: 'PATCH', body }),
};

/**
 * Hook-like function for reactive API calls (returns a function that manages state)
 * Useful when you need to track loading state in the UI
 * @param {string} url - The API endpoint URL
 * @param {Object} options - Request options
 * @returns {Function} - Function that executes the request and returns a promise
 */
function createApiCall(url, options = {}) {
    let isLoading = false;
    let lastResult = { data: null, error: null, isLoading: false };

    return async function executeRequest(overrideOptions = {}) {
        isLoading = true;
        lastResult.isLoading = true;

        const mergedOptions = { ...options, ...overrideOptions };
        const result = await useApi(url, mergedOptions);

        isLoading = false;
        lastResult = result;

        return result;
    };
}

/**
 * Utility for handling multiple concurrent API calls
 * @param {Array<{url: string, options: Object}>} requests - Array of request configurations
 * @returns {Promise<Array<{data: any, error: string|null, isLoading: boolean}>>}
 */
async function useApiAll(requests) {
    const promises = requests.map(req => useApi(req.url, req.options));
    return Promise.all(promises);
}

/**
 * Export the main functions
 */
if (typeof module !== 'undefined' && module.exports) {
    // Node.js environment
    module.exports = { useApi, api, createApiCall, useApiAll };
} else {
    // Browser environment - attach to window
    window.useApi = useApi;
    window.api = api;
    window.createApiCall = createApiCall;
    window.useApiAll = useApiAll;
}