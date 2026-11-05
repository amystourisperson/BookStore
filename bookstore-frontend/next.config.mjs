/** @type {import('next').NextConfig} */
const nextConfig = {
  output: 'standalone',
  experimental: { cpus: 1 },
  async rewrites() {
    return [
      { source: '/api/:path*', destination: 'http://127.0.0.1:8081/:path*' },
    ];
  },
  typescript: {
    ignoreBuildErrors: true,
  },
  images: {
    unoptimized: true,
  },
}

export default nextConfig
